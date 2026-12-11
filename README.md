# InterviewIQ

InterviewIQ combines a Spring Boot API, a React/Vite app, and a Flask measurement service. The default database is file-backed H2. Schema updates are managed by JPA.

## Run locally

Use JDK 23, a Node.js version supported by the frontend's Vite installation, and Python 3.10 or newer with wheels available for the installed MediaPipe and scikit-learn versions. Open three PowerShell terminals from the repository root.

```powershell
cd backend
# Optional. Omit GEMINI_API_KEY to use deterministic fallback.
$env:GEMINI_API_KEY = "<your key>"
.\mvnw.cmd spring-boot:run
```

```powershell
cd frontend
npm ci
npm run dev
```

```powershell
cd ml_service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
# Optional. Point to an official MediaPipe FaceLandmarker .task model file.
$env:FACE_LANDMARKER_MODEL = "C:\path\to\face_landmarker.task"
.\.venv\Scripts\python.exe app.py
```

Open [InterviewIQ](http://localhost:5173). The Java API uses port 8080, and the Flask service binds to localhost on port 5000. Set `VITE_API_BASE_URL` and `VITE_ML_BASE_URL` to override the frontend endpoints. Update `CORS_ALLOWED_ORIGINS` and `ML_ALLOWED_ORIGINS` if your frontend uses a different origin. Set a deployment-specific `JWT_SECRET` outside local development.

### Start with PostgreSQL

From the project root, run `.\start-postgresql.bat` or double-click that file. The launcher uses PostgreSQL binaries in `backend/target/local-postgres/bin`, a directory supplied through `POSTGRES_BIN`, or Docker Compose. PostgreSQL binds to `127.0.0.1:5432` and uses the local development database `ai_interview`. The launcher activates Spring's `postgres` profile. Close previous InterviewIQ service windows before switching profiles. You can also start the database and backend separately.

```powershell
.\database\start-postgres.ps1
cd backend
$env:SPRING_PROFILES_ACTIVE = "postgres"
.\mvnw.cmd spring-boot:run
```

For an existing PostgreSQL installation or a hosted database, set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` to that server's connection settings. Start the original launcher without the `postgres` argument to continue using H2.

To import a previous H2 database, initialize the PostgreSQL tables by starting the backend once, then run `.\database\import-h2.ps1 -H2File "C:\path\to\interviewiq.mv.db"` from the project root with the older backend stopped. The script reads H2 without modifying it, repairs legacy PostgreSQL text references, preserves ownership, and records imported IDs so reruns avoid duplicates. It skips usernames or emails already in PostgreSQL and prints import counts. Use `-RepairOnly` to repair legacy PostgreSQL text without importing H2.

## Research workflows

- **Validation.** Assign a trusted study account `ROLE_RATER` or `ROLE_ADMIN` in the database after normal registration. New accounts receive `ROLE_USER`. Open `/validation` and submit a rating for a question and transcript. Each account can revise its rating for a question. Reveal agreement results after ratings are collected to keep human scoring blind. The report counts each human/AI pair, uses average ranks for Spearman ties, and uses equal-width low, middle, and high bins on the 0–10 scale for Cohen's kappa. Undefined statistics appear blank in CSV.
- **Fairness.** Open `/fairness` with an admin account. Supply an interview question, one answer, and 2–12 candidate context variants. Export the exact comparison shown. The check flags criterion spreads greater than 0.5. A fallback run uses identity-independent rules for every variant, so a zero spread there describes those rules. Changes across Gemini variants can include model variability. This is a sensitivity check, and the results cannot establish demographic parity.
- **Metrics and survey.** Studies can still set `studyTag` to `pre` or `post` through the interview-start API. The normal dashboard starts an interview without a study tag. After completion, participants can submit a five-item survey. Admins can export data, view mean and nearest-rank p95 latency, and compare paired study phases in `/metrics`.
- **Resume match.** After signing in, select a company and one of its listed practice roles. Upload a searchable PDF, Word DOCX, or UTF-8 TXT document. The app shows matching resume excerpts and missing skills. Image-only PDFs need a text layer before uploading. For a specific vacancy, paste the job description and compare it using TF-IDF cosine similarity. **Practice my gaps** targets up to five missing skills or terms.
- **Scores.** The dashboard and **My scores** show a pie chart of completed interviews by score band. Open an evaluation to see each question beside its submitted answer.
- **Interview questions.** HR uses the same five questions in order. Technical, coding, aptitude, and skill-gap interviews generate questions one at a time. The local fallback uses the interview type, role or gap, and difficulty to construct questions when Gemini is unavailable.
- **Delivery.** Give consent before enabling devices. The English filler list is lexical and can include legitimate uses of words such as “like” and “so.” Timed metrics use recognized speech and elapsed dictation time. Long-pause counts are gaps over two seconds between final recognition events, which may reflect recognition buffering. Camera alignment uses FaceLandmarker iris and face geometry and reports the percentage of sampled frames meeting the thresholds. Volume is raw microphone RMS on a 0–1 scale. Fluency is a filler-based percentage. Browser locales configure speech recognition and synthesis. The English STAR and filler rules do not offer equivalent coverage across locales. These measurements describe delivery signals.
- **Session recording.** Select **Start camera recording** and allow camera and microphone access. Video and microphone audio are saved in the same clip. **Camera only** opts out of audio. Stop recording or finish the interview to save the last clip, then open **Recordings** to play or download it.
- **Coding assessment.** JavaScript, TypeScript, and Python 3 run in the browser. C, C++, Java, Go, Rust, C#, and Ruby use [Paiza.IO](https://paiza.io/) after you confirm sending the code and input. **Test runner** reports its status separately from your solution output. For Java, paste a complete `public class Main` containing `public static void main(String[] args)`. **Compile & run** sends the source as written and shows what it prints to standard output.
- **Worked answers.** Aptitude results show calculations. New technical questions include a worked answer from Gemini or the local technical question bank. An older question can lack a saved reference.
- **Privacy and sharing.** Recording storage starts off. Turning it off removes stored clips. Privacy exports and deletes personal data. Mentor links contain transcripts and derived metrics and expire after seven days. Recordings remain private.

## API

The Java API expects a bearer JWT except for public registration, login, health, and shared reports.

| Area | Endpoints |
| --- | --- |
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/health` |
| Profile | `GET /api/users/me`, `GET /api/users/companies`, `PUT /api/users/company` |
| Resume | `POST /api/resumes/upload` (multipart file), `GET /api/resumes/latest`, `GET /api/resumes/role-match` |
| Interviews | `POST /api/interviews/start`, `POST /api/interviews/{id}/submit-answer`, `POST /api/interviews/{id}/complete`, `GET /api/interviews/history`, `GET /api/interviews/{id}/feedback` |
| Validation | `GET /api/validation/questions`, `POST /api/validation/questions/{id}`, `GET /api/validation/report`, `GET /api/validation/report.csv` |
| Fairness | `POST /api/fairness/check` (admin); export the returned run from the page |
| Privacy | `GET /api/me/privacy`, `PUT /api/me/privacy`, `POST /api/me/recordings/{questionId}` (multipart file), `GET /api/me/export`, `DELETE /api/me/data` |
| Session recordings | `GET /api/me/session-recordings`, `POST /api/me/session-recordings/{interviewId}/{clipId}` (multipart file), `GET /api/me/session-recordings/interviews/{interviewId}`, `GET /api/me/session-recordings/{clipId}` |
| Hosted compiler | `POST /api/coding/run` (authenticated, requires explicit consent) |
| Mentor sharing | `POST /api/interviews/{id}/share`, `DELETE /api/interviews/{id}/share`, `GET /api/shared/{token}` |
| Study | `POST /api/interviews/{id}/survey`, `GET /api/metrics`, `GET /api/metrics/questions.csv`, `GET /api/metrics/surveys.csv` (metrics are admin-only) |
| Flask | `GET /api/health`, `POST /api/analyze-speech`, `POST /api/analyze-frame`, `POST /api/ats-score` |

`POST /api/interviews/start` requires a saved company and role and accepts an optional `studyTag`. New interviews use English. `POST /api/interviews/{id}/submit-answer` accepts the active question ID, transcript, and optional speech measurements. Research exports keep the weighted 0–10 criteria, while feedback shows plain-language levels and scores out of 100.

## Verification

```powershell
cd backend
.\mvnw.cmd compile
.\mvnw.cmd test
```

```powershell
cd frontend
npm run build
```

```powershell
cd ml_service
.\.venv\Scripts\python.exe -m pip install pytest
.\.venv\Scripts\python.exe -m pytest
```
