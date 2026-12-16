#!/usr/bin/env python3
"""Read a Telegram channel into feed/feed.json.

Channels are named only by environment variables, never in this file:
TG_API_ID, TG_API_HASH, TG_SESSION (a Telethon StringSession), plus
TG_CH_OWN_ID / TG_CH_OWN_HASH for the announcements channel, and
optionally TG_CH_MAIN_ID / TG_CH_MAIN_HASH for a second channel that
fills the top-level block. With that pair unset the top-level block is
empty and the file carries only the announcements channel.

No secret, channel id or invite link is ever written into the feed.
"""
import asyncio
import datetime
import json
import os
import pathlib
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request

from telethon import TelegramClient
from telethon.sessions import StringSession
from telethon.errors import InviteRequestSentError, UserAlreadyParticipantError
from telethon.tl.functions.messages import CheckChatInviteRequest, ImportChatInviteRequest
from telethon.tl.types import (
    InputChannel,
    PeerChannel,
    DocumentAttributeAudio,
    DocumentAttributeFilename,
    DocumentAttributeImageSize,
    DocumentAttributeSticker,
    DocumentAttributeVideo,
    MessageMediaDocument,
    MessageMediaPhoto,
)

REQUIRED = ("TG_API_ID", "TG_API_HASH", "TG_SESSION")
_missing = [k for k in REQUIRED if not os.environ.get(k)]
if _missing:
    print("not configured yet, missing " + ", ".join(_missing))
    sys.exit(0)

API_ID = int(os.environ["TG_API_ID"])
API_HASH = os.environ["TG_API_HASH"]
SESSION = os.environ["TG_SESSION"]

REPO = "https://raw.githubusercontent.com/shubham-sharma-06543/ARSD-Campus/feed-data/feed"
IST = datetime.timezone(datetime.timedelta(hours=5, minutes=30))

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = ROOT / "feed"
MEDIA = pathlib.Path(tempfile.mkdtemp(prefix="feed-media-"))  # scratch only, never committed
FEED = DATA / "feed.json"
STATE = DATA / "state.json"
REPO_SLUG = "shubham-sharma-06543/ARSD-Campus"
GH_TOKEN = os.environ.get("GITHUB_TOKEN", "")
RELEASES = {}
ASSET_INDEX = {}

MAX_FILE_BYTES = 30 * 1024 * 1024       # one media file; bigger ones are listed, not hosted
MAX_BYTES_PER_RUN = 600 * 1024 * 1024   # all media in one run
MAX_NEW_PER_RUN = 200                   # messages fetched per run
LATEST_WINDOW = 30                      # re-read for edits and new posts
DOC_EXTS = {".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".csv", ".zip"}


def iso(dt):
    if dt is None:
        return None
    return dt.astimezone(IST).isoformat(timespec="seconds")


def load_json(path, default):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return default


def gh_request(method, url, data=None, content_type=None):
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Authorization", f"Bearer {GH_TOKEN}")
    req.add_header("Accept", "application/vnd.github+json")
    req.add_header("X-GitHub-Api-Version", "2022-11-28")
    if content_type:
        req.add_header("Content-Type", content_type)
    with urllib.request.urlopen(req, timeout=120) as resp:
        body = resp.read()
    return json.loads(body) if body else {}


def release_id(tag, month_label):
    """The release that holds one month of media, created on first use."""
    if tag in RELEASES:
        return RELEASES[tag]
    try:
        found = gh_request("GET", f"https://api.github.com/repos/{REPO_SLUG}/releases/tags/{tag}")
        rid = found["id"]
    except urllib.error.HTTPError as exc:
        if exc.code != 404:
            raise
        created = gh_request("POST", f"https://api.github.com/repos/{REPO_SLUG}/releases",
                             json.dumps({"tag_name": tag, "name": month_label,
                                         "prerelease": True, "target_commitish": "main"}).encode(),
                             "application/json")
        rid = created["id"]
        print(f"  created release {tag}")
    RELEASES[tag] = rid
    return rid


def month_of(post_date):
    year, month = post_date[:7].split("-")
    names = ["January", "February", "March", "April", "May", "June", "July",
             "August", "September", "October", "November", "December"]
    return f"feed-media-{year}-{month}", f"Feed media, {names[int(month) - 1]} {year}"


def upload(path, name, post_date):
    """Put one file on the monthly release and return its public URL."""
    tag, label = month_of(post_date)
    rid = release_id(tag, label)
    url = (f"https://uploads.github.com/repos/{REPO_SLUG}/releases/{rid}/assets"
           f"?name={urllib.parse.quote(name)}")
    try:
        got = gh_request("POST", url, path.read_bytes(), "application/octet-stream")
        return got["browser_download_url"]
    except urllib.error.HTTPError as exc:
        if exc.code != 422:  # 422 = an asset with this name is already there
            raise
        if rid not in ASSET_INDEX:
            index, page = {}, 1
            while True:
                batch = gh_request("GET", f"https://api.github.com/repos/{REPO_SLUG}/releases/{rid}"
                                          f"/assets?per_page=100&page={page}")
                for item in batch:
                    index[item["name"]] = item["browser_download_url"]
                if len(batch) < 100:
                    break
                page += 1
            ASSET_INDEX[rid] = index
        found = ASSET_INDEX[rid].get(name)
        if found:
            return found
        raise


def media_kind_and_attrs(msg):
    """Return (kind, needs_download, extra) for one message.

    kinds: photo, video, audio, voice, document, other
    """
    extra = {"file_name": None, "mime_type": None, "width": None, "height": None,
             "duration": None, "has_thumb": False}
    if isinstance(msg.media, MessageMediaPhoto):
        return "photo", True, extra
    if not isinstance(msg.media, MessageMediaDocument):
        return None, False, extra
    doc = msg.media.document
    attrs = doc.attributes
    name = None
    kind = None
    for a in attrs:
        if isinstance(a, DocumentAttributeFilename):
            name = a.file_name
        elif isinstance(a, DocumentAttributeImageSize):
            extra["width"], extra["height"] = a.w, a.h
        elif isinstance(a, DocumentAttributeVideo):
            extra["width"], extra["height"] = a.w, a.h
            extra["duration"] = int(a.duration) if a.duration else None
            kind = "video"
        elif isinstance(a, DocumentAttributeAudio):
            extra["duration"] = int(a.duration) if a.duration else None
            kind = "voice" if a.voice else "audio"
        elif isinstance(a, DocumentAttributeSticker):
            kind = "other"
    extra["file_name"] = name
    extra["mime_type"] = doc.mime_type
    extra["has_thumb"] = bool(doc.thumbs)
    if kind:
        return kind, kind != "other", extra
    if doc.mime_type and doc.mime_type.startswith("image/"):
        return "photo", True, extra
    return "document", True, extra


def doc_extension(msg, extra):
    name = extra.get("file_name") or ""
    ext = pathlib.Path(name).suffix.lower()
    if ext:
        return ext
    mime = (extra.get("mime_type") or "").lower()
    guess = {
        "application/pdf": ".pdf",
        "application/zip": ".zip",
        "image/jpeg": ".jpg",
        "image/png": ".png",
    }.get(mime)
    return guess or ".bin"


def clean_name(name):
    if not name:
        return None
    keep = "".join(c for c in name if c.isalnum() or c in " ._-()[]")
    return keep.strip()[:120] or None


ENTITY_NAMES = {
    "MessageEntityBold": "bold",
    "MessageEntityItalic": "italic",
    "MessageEntityUnderline": "underline",
    "MessageEntityStrike": "strike",
    "MessageEntityCode": "code",
    "MessageEntityPre": "pre",
    "MessageEntityTextUrl": "text_url",
    "MessageEntityUrl": "url",
    "MessageEntityMention": "mention",
    "MessageEntityMentionName": "text_mention",
    "MessageEntityHashtag": "hashtag",
    "MessageEntityEmail": "email",
    "MessageEntityPhone": "phone",
    "MessageEntitySpoiler": "spoiler",
    "MessageEntityBlockquote": "blockquote",
    "MessageEntityCashtag": "cashtag",
    "MessageEntityBotCommand": "bot_command",
}


def slice_utf16(text, offset, length):
    """Telegram counts offsets in UTF-16 code units, same as Kotlin strings."""
    raw = text.encode("utf-16-le")
    return raw[offset * 2:(offset + length) * 2].decode("utf-16-le", "ignore")


def read_entities(msg, text):
    """Formatting and links, exactly where Telegram puts them."""
    entities = []
    links = []
    for e in (getattr(msg, "entities", None) or []):
        kind = ENTITY_NAMES.get(type(e).__name__, "other")
        piece = slice_utf16(text, e.offset, e.length)
        item = {"type": kind, "offset": e.offset, "length": e.length, "text": piece}
        url = getattr(e, "url", None)
        if not url and kind == "url":
            url = piece  # a bare URL in the text is its own link
        if url:
            item["url"] = url
            links.append({"url": url, "offset": e.offset, "length": e.length, "text": piece})
        entities.append(item)
    return entities, links


async def build_post(client, msgs, budget, assets, persist, prefix=""):
    """Turn one message or one album into a feed post.

    Media is uploaded to the monthly GitHub release and only its URL is kept
    in the feed. Every file is uploaded once; the name is the key.
    """
    msgs = sorted(msgs, key=lambda m: m.id)
    post_id = msgs[0].id
    post_date = iso(msgs[0].date)
    text = ""
    text_msg = None
    edited = None
    for m in msgs:
        if m.message and not text:
            text = m.message
            text_msg = m
        if getattr(m, "edit_date", None) and (edited is None or m.edit_date > edited):
            edited = m.edit_date
    media = []
    for idx, m in enumerate(msgs):
        kind, want, extra = media_kind_and_attrs(m)
        if kind is None:
            continue
        size = getattr(m.file, "size", None) if m.file else None
        entry = {
            "kind": kind,
            "url": None,
            "hosted": False,
            "file_name": clean_name(extra.get("file_name")),
            "size_bytes": size,
            "mime_type": extra.get("mime_type"),
            "width": extra.get("width"),
            "height": extra.get("height"),
            "duration_seconds": extra.get("duration"),
            "thumbnail_url": None,
        }
        too_big = size is not None and size > MAX_FILE_BYTES
        if want and not too_big:
            ext = ".jpg" if kind == "photo" else doc_extension(m, extra)
            fname = f"{prefix}{post_id}_{idx}{ext}"
            url = assets.get(fname)
            if not url and GH_TOKEN and budget["bytes"] < MAX_BYTES_PER_RUN:
                path = MEDIA / fname
                if not path.exists():
                    try:
                        await client.download_media(m, file=str(path))
                    except Exception as exc:  # noqa: BLE001 - one bad file must not stop the run
                        print(f"  download {fname} failed: {type(exc).__name__}")
                if path.exists():
                    try:
                        url = upload(path, fname, post_date)
                        assets[fname] = url
                        persist()
                        budget["files"] += 1
                        budget["bytes"] += path.stat().st_size
                    except Exception as exc:  # noqa: BLE001
                        print(f"  upload {fname} failed: {type(exc).__name__}")
                    finally:
                        path.unlink(missing_ok=True)
            if url:
                entry["url"] = url
                entry["hosted"] = True
                if kind in ("video", "audio") and extra.get("has_thumb"):
                    tkey = f"{prefix}{post_id}_{idx}_thumb.jpg"
                    turl = assets.get(tkey)
                    if not turl:
                        try:
                            await client.download_media(m, thumb=-1,
                                                        file=str(MEDIA / f"{prefix}{post_id}_{idx}_thumb"))
                        except Exception as exc:  # noqa: BLE001
                            print(f"  thumb {tkey} failed: {type(exc).__name__}")
                        found = sorted(MEDIA.glob(f"{prefix}{post_id}_{idx}_thumb*"))
                        if found:
                            try:
                                turl = upload(found[0], tkey, post_date)
                                assets[tkey] = turl
                                persist()
                            except Exception as exc:  # noqa: BLE001
                                print(f"  thumb upload {tkey} failed: {type(exc).__name__}")
                            finally:
                                found[0].unlink(missing_ok=True)
                    entry["thumbnail_url"] = turl
        media.append(entry)
    entities, links = read_entities(text_msg, text) if text_msg is not None else ([], [])
    return {
        "id": post_id,
        "date": post_date,
        "text": text,
        "entities": entities,
        "links": links,
        "edited_at": iso(edited),
        "media": media,
    }



def _channel_from_env(id_var, hash_var):
    cid, chash = os.environ.get(id_var), os.environ.get(hash_var)
    if not cid or not chash:
        return None
    return {"channel_id": int(cid), "access_hash": int(chash)}


OWN = _channel_from_env("TG_CH_OWN_ID", "TG_CH_OWN_HASH")
if OWN is None:
    print("not configured: TG_CH_OWN_ID / TG_CH_OWN_HASH are missing")
    sys.exit(0)
OWN["key"] = "announcements"
OWN["prefix"] = "ann"
OWN["photo"] = "announcements_photo.jpg"

MAIN = _channel_from_env("TG_CH_MAIN_ID", "TG_CH_MAIN_HASH")
if MAIN is not None:
    MAIN["key"] = "primary"
    MAIN["prefix"] = ""
    MAIN["photo"] = "channel_photo.jpg"

# the empty top-level block a reader sees while the second channel is off
EMPTY_PRIMARY = {
    "generated_at": None,
    "channel": {"id": "0", "title": "ARSD College channel", "photo_url": None,
                "photo_updated_at": None, "post_count": 0},
    "posts": [],
}


async def resolve(client, known_id, known_hash):
    """Find the channel from its pinned id and access hash, never by name."""
    entity = None
    if known_id and known_hash:
        entity = InputChannel(int(known_id), int(known_hash))
    if entity is None and known_id:
        try:
            entity = await client.get_entity(PeerChannel(int(known_id)))
        except Exception:  # noqa: BLE001
            entity = None
    if entity is None and known_id:
        try:
            async for dialog in client.iter_dialogs(limit=300):
                ent = dialog.entity
                if getattr(ent, "id", None) == int(known_id):
                    entity = ent
                    break
        except Exception as exc:  # noqa: BLE001
            print(f"  dialog lookup failed: {type(exc).__name__}")
            entity = None
    return entity


async def run_channel(client, spec, prev, state, assets, persist):
    key = spec["key"]
    slot = state["channels"].setdefault(key, {})
    prev_channel = (prev or {}).get("channel") or {}
    prev_posts = (prev or {}).get("posts") or []

    known_id = slot.get("channel_id") or prev_channel.get("id")
    entity = await resolve(client, known_id or spec.get("channel_id"),
                           slot.get("access_hash") or spec.get("access_hash"))
    if entity is None:
        print(f"  {key}: unresolved, keeping the previous block", file=sys.stderr)
        return prev, False

    chan_id = getattr(entity, "id", None) or getattr(entity, "channel_id", None)
    slot["channel_id"] = chan_id
    slot["access_hash"] = getattr(entity, "access_hash", None) or slot.get("access_hash")
    title = getattr(entity, "title", None) or prev_channel.get("title")
    print(f"  {key}: channel {chan_id} {title or ''}")

    photo_path = DATA / "media" / spec["photo"]
    photo_path.parent.mkdir(parents=True, exist_ok=True)
    photo_id = getattr(getattr(entity, "photo", None), "photo_id", None)
    photo_updated = slot.get("photo_updated_at") or prev_channel.get("photo_updated_at")
    if photo_id and slot.get("photo_id") != photo_id:
        try:
            got = await client.download_profile_photo(entity, file=str(photo_path))
            if got:
                slot["photo_id"] = photo_id
                photo_updated = iso(datetime.datetime.now(IST))
        except Exception as exc:  # noqa: BLE001
            print(f"  {key}: photo failed: {type(exc).__name__}")
    slot["photo_updated_at"] = photo_updated

    posts = {p["id"]: p for p in prev_posts}
    fetched = []
    latest = await client.get_messages(entity, limit=LATEST_WINDOW)
    fetched.extend(latest)
    # a post deleted in Telegram must disappear here too, or the app shows a ghost
    if latest:
        live_ids = {m.id for m in latest}
        lowest = min(live_ids)
        gone = [pid for pid in list(posts) if pid >= lowest and pid not in live_ids]
        for pid in gone:
            posts.pop(pid, None)
        if gone:
            print(f"  {key}: removed {len(gone)} post(s) deleted in Telegram: {gone}")
    newest_id = max(posts) if posts else 0
    if newest_id:
        async for m in client.iter_messages(entity, min_id=newest_id, reverse=True, limit=MAX_NEW_PER_RUN):
            fetched.append(m)
    if not slot.get("backfill_done"):
        while budget_files_ok(persist):
            batch = await client.get_messages(entity, max_id=slot.get("oldest_id") or 0, limit=MAX_NEW_PER_RUN)
            if not batch:
                slot["backfill_done"] = True
                break
            fetched.extend(batch)
            slot["oldest_id"] = min(m.id for m in batch)
            print(f"  {key}: backfill to id {slot['oldest_id']}")
            if len(batch) < MAX_NEW_PER_RUN:
                slot["backfill_done"] = True
                break
            await asyncio.sleep(1)

    groups, seen = {}, set()
    for m in fetched:
        if m.action is not None or m.id in seen:
            continue
        seen.add(m.id)
        gkey = m.grouped_id if m.grouped_id else f"m{m.id}"
        groups.setdefault(gkey, []).append(m)

    new_count = 0
    for gkey, msgs in groups.items():
        post = await build_post(client, msgs, state["budget"], assets, persist, spec["prefix"])
        if post["id"] not in posts:
            new_count += 1
        posts[post["id"]] = post

    ordered = [posts[i] for i in sorted(posts, reverse=True)]
    channel_block = {
        "id": chan_id,
        "title": title,
        "photo_url": f"{REPO}/media/{spec['photo']}" if photo_path.exists() else None,
        "photo_updated_at": photo_updated,
        "post_count": len(ordered),
    }
    changed = prev_posts != ordered or prev_channel != channel_block
    if not slot.get("generated_at"):
        slot["generated_at"] = (prev or {}).get("generated_at")
    if changed:
        slot["generated_at"] = iso(datetime.datetime.now(IST))
    slot["newest_id"] = max(posts) if posts else 0
    print(f"  {key}: {len(ordered)} posts, new {new_count}, changed={changed}")
    return {"generated_at": slot.get("generated_at"), "channel": channel_block, "posts": ordered}, changed


def budget_files_ok(_persist):
    return True


async def main():
    DATA.mkdir(parents=True, exist_ok=True)
    (DATA / "media").mkdir(parents=True, exist_ok=True)
    state = load_json(STATE, {})
    feed = load_json(FEED, {"schema": 1, "posts": [], "channel": {}})
    state.setdefault("channels", {})
    state.setdefault("budget", {"bytes": 0, "files": 0})
    # migrate the single-channel state this fetcher used before
    if "channel_id" in state or "oldest_id" in state:
        college = state["channels"].setdefault("college", {})
        for old, new in (("channel_id", "channel_id"), ("channel_access_hash", "access_hash"),
                         ("oldest_id", "oldest_id"), ("backfill_done", "backfill_done"),
                         ("newest_id", "newest_id"), ("photo_id", "photo_id"),
                         ("photo_updated_at", "photo_updated_at")):
            if old in state and new not in college:
                college[new] = state[old]
        for old in ("channel_id", "channel_access_hash", "oldest_id", "backfill_done",
                    "newest_id", "photo_id", "photo_updated_at"):
            state.pop(old, None)
    assets = state.get("assets") or {}

    def persist():
        state["assets"] = assets
        STATE.write_text(json.dumps(state, indent=1) + "\n", encoding="utf-8")

    client = TelegramClient(StringSession(SESSION), API_ID, API_HASH)
    await client.connect()
    if not await client.is_user_authorized():
        print("SESSION NOT AUTHORIZED", file=sys.stderr)
        return 2
    me = await client.get_me()
    print(f"signed in as {me.id}")

    prev_primary = {"generated_at": feed.get("generated_at"),
                    "channel": feed.get("channel") or {}, "posts": feed.get("posts") or []}
    prev_ann = feed.get("announcements") or {"channel": {}, "posts": []}

    if MAIN is not None:
        primary, _ = await run_channel(client, MAIN, prev_primary, state, assets, persist)
    else:
        primary = EMPTY_PRIMARY
    ann, _ = await run_channel(client, OWN, prev_ann, state, assets, persist)

    stamps = [b.get("generated_at") for b in (primary, ann) if b.get("generated_at")]
    out = {
        "schema": 1,
        # the file's own timestamp: the newest of the blocks, so a reader
        # watching this one field sees every change
        "generated_at": max(stamps) if stamps else None,
        "channel": primary["channel"],
        "posts": primary["posts"],
        "announcements": ann,
    }
    same = (feed.get("channel") == out["channel"] and feed.get("posts") == out["posts"]
            and (feed.get("announcements") or None) == out["announcements"])
    if same:
        print("no changes")
    else:
        FEED.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print("feed written")

    persist()
    session_path = os.environ.get("TG_SESSION_FILE")
    if session_path:
        try:
            pathlib.Path(session_path).write_text(client.session.save())
            pathlib.Path(session_path).chmod(0o600)
        except Exception as exc:  # noqa: BLE001
            print(f"could not save the session file: {type(exc).__name__}")
    await client.disconnect()
    print(f"media {state['budget']['files']} files {state['budget']['bytes'] // 1024} KB")
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
