# Screens

Every picture here is drawn by the app's own render harness, from the code in this repository.
They are phone portrait.

The data in them is invented: a made-up student, made-up attendance, made-up exam dates. None of
it is a real student's record and none of it comes from the college. The one real thing in these
pictures is the campus photography, which is the developer's own and ships inside the app with a
caption written for each picture.

| File | Screen |
| --- | --- |
| `home.png` | Home, with the record and the day at the top |
| `home-pictures.png` | Home, scrolled to "Campus in pictures" at the end |
| `pictures-see-all.png` | The See all list: one picture per row with its caption |
| `updates.png` | Updates, the developer's own channel |
| `notices.png` | Notices, the college's public notices |
| `attendance.png` | Attendance |
| `academics.png` | Academics, on the timetable |
| `exams.png` | Exams |
| `you.png` | The You tab |
| `welcome.png` | The welcome screen: what the app is, who it is for, and the one way in |

`welcome-1.png`, `welcome-2.png` and `welcome-3.png` are still in this folder from the three-page
tour that 2.6.0 replaced with one welcome screen. They are stale: they show screens the app no
longer has, so do not use them in a store listing or a README. They are kept rather than deleted
because nothing here can draw their replacements yet: the render harness has the cases (`welcome`,
`welcome-large`, `welcome-small`, `signin-rejected`, `login-unreachable`, `login-busy`) but no build
has run to produce the pictures. Regenerate the whole set when a build exists, then delete them.
