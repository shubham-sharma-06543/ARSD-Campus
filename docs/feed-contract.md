# Channel feed: the contract the app reads

Written down so the app and the fetcher cannot drift apart.

- Feed: `https://raw.githubusercontent.com/shubham-sharma-06543/ARSD-Campus/feed-data/feed/feed.json`
- Fetcher: `feed/fetch.py` on the `feed-data` branch. Channels are named only by environment
  variables; no channel id, invite link or post is stored in the repository.

```json
{
  "schema": 1,
  "generated_at": "2026-12-15T21:41:40+05:30",
  "channel": {
    "id": "0",
    "title": "ARSD College channel",
    "photo_url": null,
    "photo_updated_at": null,
    "post_count": 0
  },
  "posts": [],
  "announcements": {
    "generated_at": "2026-12-15T21:41:40+05:30",
    "channel": { "id": 1, "title": "…", "photo_url": "https://… | null", "post_count": 2 },
    "posts": [
      {
        "id": 5,
        "date": "2026-12-15T21:38:31+05:30",
        "text": "plain text, empty if media-only",
        "entities": [{ "type": "bold", "offset": 0, "length": 4, "text": "Text" }],
        "links": [{ "url": "https://…", "offset": 12, "length": 23, "text": "https://…" }],
        "edited_at": null,
        "media": []
      }
    ]
  }
}
```

Rules the reader can rely on:

- `schema` is `1`. A newer value is not guessed at; the app says the feed is newer than it reads.
- `generated_at` at the top is the newest of the blocks, so watching that one field sees every change.
- `channel` is always present with a non-empty `title`; the app cannot read a feed without it.
  While the college channel is not being read, it carries `id: "0"` and `posts: []`.
- `posts` is the channel in the top-level `channel` block, newest first.
- `announcements` is a separate channel with its own name and its own posts, never mixed into the
  top-level one. A reader that does not know this key simply has one channel.
- A post's `media` entry with `hosted: false` means the file was too large to host; the post says so
  instead of offering a link that does not work.
- Deleted posts are removed from the file; a post that disappears in the channel disappears here.
