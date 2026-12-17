# College pages the app reads

**Checked:** 2026-12-13, against the college's public pages and against the developer's own
signed-in student account.

This file records the shape of the data the app takes from each page and the rule its parser
follows. It is a map of the data, not a walkthrough of the portal: the app is the only client that
reads these pages, and nothing here is needed to sign in.

---

## 1. Public pages

| Source | URL | What the app takes from it |
|---|---|---|
| College website | `https://arsdcollege.ac.in/` | Home announcements and navigation links. |
| Announcements | `https://arsdcollege.ac.in/announcements.aspx` | 70+ `.announcement-item-card` items; each card has `.day-text`, `.month-year-text` and `a.announcement-main-title` pointing at `/Uploads/Announcements/*.pdf` or `.jpeg`. Read with Jsoup, no WebView. |
| Department timetables | `https://arsdcollege.ac.in/time_table_academics.aspx` | Links to the 2026-27 department `.xlsx` files under `time-table/`, offered as official downloads. |
| Academic calendar | `https://arsdcollege.ac.in/academic_calendar.aspx` | Links to the DU and college calendar PDFs (`uploads/*.pdf`). |
| Scholarships | `https://arsdcollege.ac.in/scholarships.aspx` | Table of scholarships, memorial prizes, criteria and courses. |
| Help desk | `https://arsdcollege.ac.in/help_desk.aspx` | Table of dealing assistants: name, stream, and a contact cell holding a phone number and an email address. |
| Question papers, library, societies, grievance, FAQ, contact, IA monitoring committee | `questionpapers.aspx`, `library.aspx`, `student_societies.aspx`, `grievance_redressal.aspx`, `faq.aspx`, `contact.aspx`, `internal_assessment_monitoring_committee.aspx` | Official links, opened in the in-app article reader. |
| Prospectus and handbook | `pdf/ARSDC%20Prospectus%202026-27-1.pdf`, `pdf/Student%20Handbook%202024-25.pdf` | The prospectus opens in the app; the ~66 MB handbook goes to the browser or a download manager. |
| Fee payment | `https://www.arsdcollege.in/OnlinePayment_ARSD/Student_Login.aspx` | Opened in a Chrome Custom Tab only, so UPI and bank redirects work outside WebView. |
| DU exam portal and datesheet index | `https://exam.du.ac.in/exam/`, `https://misc.exam.du.ac.in/datesheetnd26/` | The index links the active UG and NEP datesheets; the `.pdf` paths use backslashes (`assets\NEP\...`), which are normalised to `/`. |
| DU Samarth | `https://slc.uod.ac.in/` | Opened in the browser for admit cards, exam forms and marksheets. |

## 2. Data read from a student's own signed-in pages

The app reads these with that student's own credentials and only for the student signed in. Each
row is the data taken and the rule applied to it; a page that is missing, empty or unreadable must
never fail the whole refresh.

| Data | Page | Rule |
|---|---|---|
| Enrolment number, name, roll numbers, course code and name, part, semester, mobile, email, local address | `STD_Basic_Details.aspx` | Values come from the labelled cells, with a label-text fallback. A missing label leaves the field blank; it is never guessed. |
| Subject attendance by month | `Attendance_Report_Monthly.aspx` | Read for each paper type the dropdown offers (Theory `TE`, Practical `PE`, Tutorial `TU`), then deduplicated by paper code, paper type and month. Overall percentage from `#lbl_percentage`; an empty table is reported through `#lblmsg`. |
| IA and tutorial marks | `Submit_Confirmation_Of_IA_Marks.aspx` | Rows carry `PAPER_ID`, `PAPER_NAME`, `Max IA`, `IA Marks`, `Max TU`, `TU Marks`. Optional: an empty page is skipped, not treated as an error. |
| Class test, assignment and CA marks | `CT_ASSI_CA_Marks_Details.aspx` | Rows carry `PAPER_ID` or `PAPER_CODE`, `PAPER_NAME` and score columns; matched to a paper by code first, then by name. |
| Registered papers, maximum marks, faculty, section | `PaperDetails.aspx` | Columns `Course Code`, `Course Name`, `Max TH`, `MAX TH_IA`, `Faculty`, `Paper Section`. |
| Faculty mapping | `Check_Student_Faculty_Details.aspx` | `FAC_NAME`, `FAC_CODE`, `PAPER_NAME`, `Paper Code`, `PAPER SECTION`; merged with the paper list above so a paper names every teacher it has. |
| Assigned mentor | `Mentor_Details.aspx` | Mentor name, department and email. Optional. |
| Tentative exam paper preferences | `Std_Tentative_Exam_Form_New.aspx` | `Paper Code`, `Paper Name`, `Pap Type`, `Preference`, `Combination`, `Part`, `Sem`. Optional. |
| Portal menu | `Home.aspx` | Every menu link on the page, so each portal option stays reachable from Campus services. |

## 3. Pages the app deliberately does not use

- `https://arsdcollege.ac.in/announcement-2/` returns 404; `announcements.aspx` is the notice source.
- `https://www.arsdcollege.in/Modules/NoticeBoard/Notice_Board.aspx` holds one 2023 document only.
- Generic form scraping of every portal page was removed from the main UI: the read-only ASP.NET
  controls it exposed were unusable with a screen reader.
