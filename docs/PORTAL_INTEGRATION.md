# Official College Portal & Public Endpoint Integration Specification

**Verification Date:** 2026-12-13  
**Verified Method:** Direct HTTPS inspection against official college & university hosts (no unauthorized access or credential bypass).

---

## 1. Verified Public Endpoints

| Source | URL | HTTP Status | Structure & Integration Method |
|---|---|---:|---|
| **Official College Website** | `https://arsdcollege.ac.in/` | 200 OK | Static HTML; home announcements & navigation links. |
| **Official Announcements** | `https://arsdcollege.ac.in/announcements.aspx` | 200 OK | Static HTML containing 70+ `.announcement-item-card` items. Each card has `.day-text`, `.month-year-text`, and `a.announcement-main-title` (`href` to `/Uploads/Announcements/*.pdf` or `.jpeg`). Parsed natively via Jsoup (no WebView). |
| **Official Dept. Timetables** | `https://arsdcollege.ac.in/time_table_academics.aspx` | 200 OK | Static HTML listing official 2026–27 department `.xlsx` files under `time-table/*.xlsx`. Exposed as verified external downloads in Timetable. |
| **Academic Calendar** | `https://arsdcollege.ac.in/academic_calendar.aspx` | 200 OK | Static HTML listing DU/college academic calendar PDFs (`uploads/*.pdf`). |
| **Scholarships & Awards** | `https://arsdcollege.ac.in/scholarships.aspx` | 200 OK | Static HTML table of ARSD college scholarships, memorial prizes, criteria, and courses parsed via Jsoup. |
| **Help Desk & Contacts** | `https://arsdcollege.ac.in/help_desk.aspx` | 200 OK | Static HTML with verified dealing assistants (Arts, Commerce, Science) and Principal/office phone & email contacts (`principal@arsd.du.ac.in`, `+91 11 24113436`). |
| **Question Papers / Library / Societies / Grievance** | `https://arsdcollege.ac.in/questionpapers.aspx`, `library.aspx`, `student_societies.aspx`, `grievance_redressal.aspx`, `faq.aspx`, `contact.aspx`, `internal_assessment_monitoring_committee.aspx` | 200 OK | Verified official external links & in-app article reader destinations. |
| **Prospectus & Handbook** | `https://arsdcollege.ac.in/pdf/ARSDC%20Prospectus%202026-27-1.pdf`, `pdf/Student%20Handbook%202024-25.pdf` | 200 OK | Prospectus opens in-app; ~66 MB Student Handbook opens strictly in external browser/download manager. |
| **Fee Payment Portal** | `https://www.arsdcollege.in/OnlinePayment_ARSD/Student_Login.aspx` | 200 OK | External Chrome Custom Tab / browser only so UPI & bank redirects work reliably outside WebView. |
| **DU Examination Portal** | `https://exam.du.ac.in/exam/` | 200 OK | Links dynamically to active UG/NEP datesheet index pages (e.g., `https://misc.exam.du.ac.in/datesheetnd26/`). |
| **DU Datesheet Index** | `https://misc.exam.du.ac.in/datesheetnd26/` | 200 OK | Lists NEP & CBCS `.pdf` datesheets (`assets\NEP\...` with backslashes normalized to `/`). |
| **DU Samarth Portal** | `https://slc.uod.ac.in/` | 200 OK | External browser link for admit cards, exam forms, marksheets. |
| **Student Portal Login & Password Generator** | `https://arsdcollege.in/Internet/Student/Login.aspx`, `https://www.arsdcollege.in/Internet/Student/Login_Password_Generator.aspx` | 200 OK | ASP.NET WebForms (`__VIEWSTATE`, `__VIEWSTATEGENERATOR`, `__EVENTVALIDATION`, `#txtrollno`, `#txtname`, `#txtpassword`, `#btnsearch`). |

---

## 2. Authenticated Student Portal Endpoints (`https://arsdcollege.in/Internet/Student/`)

Verified against existing authorized portal client (`Portal.kt`) and public DOM structure:

| Endpoint | Purpose | Key Selectors / Fields | Reliability Notes |
|---|---|---|---|
| `Login.aspx` | Session authentication | `#txtrollno` (`maxlength=20`), `#txtname` (`maxlength=100`, uppercase), `#txtpassword` (`maxlength=20`), `#btnsearch` | Verified live POST: valid login redirects to `Home.aspx` or `Update_Mandatory_Basic_Details.aspx`; **invalid credentials return `302 -> /Internet/Student/Generate_Std_Password.aspx` which responds HTTP 404** (handled explicitly in `PortalClient.login()` as `LoginFailedException`). Sends `Origin: https://arsdcollege.in` and `Referer`. |
| `Change_Password.aspx` | Password update | Requires authenticated session (`302 -> Login.aspx` when unauthenticated) | Exposed as verified external browser link in Settings & Campus Services. |
| `Home.aspx` | Portal menu discovery | `<a href="*.aspx">` menu items | Parsed dynamically via `PortalParser.portalLinks()` into `Snapshot.portalLinks` so every portal option stays reachable in Campus Services. |
| `STD_Basic_Details.aspx` | Profile & enrolment | `#lbleno`, `#lblname`, `#lblrollno`, `#lblfname`, `#lblcoursecode`, `#lblcoursename`, `#lblpart`, `#lblsem`, `#lblmobileno`, `#lblemail`, `#lbladdress_local` (plus table-label fallback) | **Fix:** Baseline omitted `#lblcoursename`, breaking exam matching. |
| `Attendance_Report_Monthly.aspx` | Monthly subject attendance | Dropdown `#ddlpapertype`, submit `#btnsearch`, table `#gvshow`, overall `#lbl_percentage`, empty `#lblmsg` | Query all relevant paper types (`'TE'` Theory, `'PE'` Practical, `'TU'` Tutorial) or read available `<option>` values dynamically and deduplicate by `(paperCode, paperType, month)`. |
| `Submit_Confirmation_Of_IA_Marks.aspx` | IA & Tutorial marks | Table containing `PAPER_ID`, `PAPER_NAME`, `Max IA`, `IA Marks`, `Max TU`, `TU Marks` | Optional; if absent or unpopulated, must not fail login. |
| `CT_ASSI_CA_Marks_Details.aspx` | Class test / Assignment / CA | Table containing `PAPER_ID`/`PAPER_CODE`, `PAPER_NAME`, score columns | Optional; match to `MarksRow` by `paperCode` first. |
| `PaperDetails.aspx` | Registered papers, max marks, faculty, section | Table with `Course Code`, `Course Name`, `Max TH`, `MAX TH_IA`, `Faculty`, `Paper Section` | Merge with `Check_Student_Faculty_Details.aspx` if needed. |
| `Check_Student_Faculty_Details.aspx` | Faculty mapping (`gvshow`) | `FAC_NAME`, `FAC_CODE`, `PAPER_NAME`, `Paper Code`, `PAPER SECTION` | Complements `PaperDetails.aspx`. |
| `Mentor_Details.aspx` | Assigned mentor | `#lblmentor_name`, `#lblmentor_department`, `#lblemail` | Optional; must not fail login if missing. |
| `Std_Tentative_Exam_Form_New.aspx` | Tentative exam paper preferences | `Paper Code`, `Paper Name`, `Pap Type`, `Preference`, `Combination`, `Part`, `Sem` | Optional. |

---

## 3. Non-Functional / Stale Endpoints Identified & Avoided

- `https://arsdcollege.ac.in/announcement-2/` -> **404 Not Found** (do NOT use; use `https://arsdcollege.ac.in/announcements.aspx`).
- `https://www.arsdcollege.in/Modules/NoticeBoard/Notice_Board.aspx` -> Only contains a single 2023 document; keep `announcements.aspx` as primary notice source.
- `GenericReader` arbitrary form scraping (`Every page the portal has`) -> Removed from primary UI because non-functional read-only ASP.NET controls confuse students.
