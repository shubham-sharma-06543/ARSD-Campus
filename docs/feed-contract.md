# College channel feed: the contract the app reads

Written down so the app and the fetcher cannot drift apart. Supplied by the fetcher work on
15 Dec 2026. Nothing here is implemented yet; it is planned for 2.5.12.

- Feed: `https://raw.githubusercontent.com/shubham-sharma-06543/ARSD-Campus/feed-data/feed/feed.json`
- Media: `https://raw.githubusercontent.com/shubham-sharma-06543/ARSD-Campus/feed-data/feed/media/<postId>_<n>.jpg`
  (the same folder; the extension follows the `url` field and is not always `.jpg`)

```json
{
  "schema": 1,
  "generated_at": "2026-12-15T14:03:11+05:30",
  "channel": {
    "id": 123,
    "title": "…",
    "photo_url": "https://… | null",
    "photo_updated_at": "… | null",
    "post_count": 57
  },
  "posts": [
    {
      "id": 4321,
      "date": "2026-12-15T14:03:11+05:30",
      "text": "plain text, empty if media-only",
      "edited_at": null,
      "media": [
        {
          "kind": "photo|document|video|audio|other",
          "url": "https://… | null",
          "file_name": "… | null",
          "size_bytes": 185342,
          "mime_type": "image/jpeg",
          "width": 1280,
          "height": 960
        }
      ]
    }
  ]
}
```

Rules the app takes from this:
- Posts arrive newest first; every timestamp carries +05:30.
- `media` is an array, so an album is one post with several items.
- `url` is null for video and audio: show the kind only, never a player.
- An unknown `schema` value is treated as a feed the app cannot read, and it says so rather than
  guessing at the fields.
