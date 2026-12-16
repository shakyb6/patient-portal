# Local Random Forest triage API

Use synthetic inputs only. The saved text-plus-age model identified zero of 199 validation emergencies. Restrict the service to local demonstrations with disposable data. [Bundle guide](../model/random_forest_text_age/README.md)

## Start the service

From the repository root in PowerShell, use Python 3.12.

```powershell
python -m venv target/triage-api-venv
cd ai-triage
..\target\triage-api-venv\Scripts\python.exe -m pip install -r api/requirements.txt
..\target\triage-api-venv\Scripts\python.exe -m uvicorn api.app:app --host 127.0.0.1 --port 8000
```

If Windows opens the Microsoft Store alias for `python`, create the environment with `py -3.12 -m venv target/triage-api-venv`.

## Send a synthetic request

In a second PowerShell terminal, run the following command or open the interactive API docs at `http://127.0.0.1:8000/docs`.

```powershell
$sample = @{
    visitType = 'CONSULTATION'
    reasonForVisit = 'cough'
    age = 35
    takingMedication = $false
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8000/predict' -ContentType 'application/json' -Body $sample
```

The response body is `{"urgencyScore":45}`. The four demo scores are 15 for ROUTINE, 45 for SOON, 70 for URGENT and 90 for EMERGENCY. HTTP 422 indicates invalid input. HTTP 503 indicates that inference failed. A missing or unusable bundle prevents startup.

## Enable FastAPI in the Spring Boot demo

Keep FastAPI running and open another PowerShell terminal at the repository root. Use a disposable PostgreSQL database and the portal's existing `SPRING_DATASOURCE_URL`, `DB_PASSWORD` and `PORTAL_JWT_SECRET` settings for local development. Use synthetic accounts and appointment text free of identifiers.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:PORTAL_TRIAGE_ENGINE = 'fastapi'
$env:PORTAL_DEMO_EMERGENCY_OVERRIDE = 'true'
mvn spring-boot:run
```

FastAPI selection requires an explicitly active `dev` profile. Set `PORTAL_TRIAGE_FASTAPI_BASE_URL` to change the default `http://127.0.0.1:8000` to another HTTP port on `127.0.0.1`. Set `PORTAL_TRIAGE_FASTAPI_CONNECT_TIMEOUT_MS` or `PORTAL_TRIAGE_FASTAPI_READ_TIMEOUT_MS` to override the 500 ms connect and 2,000 ms read defaults. To switch back, set `PORTAL_TRIAGE_ENGINE=mock` and restart Spring Boot. The mock is also the default when the setting is absent.

An eligible synthetic consultation with reason `cough`, age 35, medication status false and affirmative ML consent scores 45. An unreachable API or invalid score sends the appointment to pending review. FastAPI also rejects blank entries in clinical lists, which a portal draft can retain. T5 still takes precedence over scoring. Submission waits for scoring before obtaining proposal holds. Staff retry waits with the patient lock held, so a slow service can delay other operations for that patient.

## Run the API tests

From `ai-triage`, use the same environment.

```powershell
..\target\triage-api-venv\Scripts\python.exe -m unittest discover -s api -v
```
