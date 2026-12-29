


# Patient Portal Progress

## Patient FHIR R4 exports

- Signed-in patients can download their own profile from **Profile** and their confirmed bookings from **My appointments**. Downloads run on click, and the appointment bundle covers eligible past and future bookings.
- The read-only routes are `GET /api/patient/fhir/profile`, `GET /api/patient/fhir/appointments`, and `GET /api/patient/fhir/appointments/{id}`. They reuse the bearer JWT, patient-only role gate, account checks, and owned appointment lookup. HAPI FHIR 8.6.0 serializes R4 Patient, Appointment, and collection Bundle resources as `application/fhir+json` with `Cache-Control: no-store`.
- The appointment export uses the existing clinic clock to interpret the stored local slot. The clock follows the JVM default timezone, so deployments serving the same data must use the same clinic timezone. The feature uses the existing database schema. [Task](CURRENT_TASK.md)
- All 161 targeted Maven tests passed with disposable PostgreSQL 18.6 enabled. These included 134 appointment API tests, 13 patient records API tests, and 14 JWT acceptance tests. Both FHIR cases also passed a focused rerun with the final clinic-time fixture. They parsed actual response bodies with HAPI R4 strict parsing and checked the mapped fields, time conversion, booking eligibility, empty bundles, cache headers, role restrictions, and patient ownership.
- Frontend lint, the production build, and both headless browser suites passed. The browser workflow checks authenticated downloads, filenames and payloads, an empty bundle, recovery after an error, and existing portal navigation.

## Patient notification design

- The full feed and dashboard preview share notification cards with event icons, timestamps, and links to the related appointment or insurance submission. The full feed distinguishes clinic appointment time from the notification timestamp and shows pagination when there is another page to navigate to. The existing notification API, ordering, and access rules are preserved.
- Frontend lint and the production build passed. The headless browser checked the dashboard preview, 320px and desktop layouts, appointment and insurance links, pagination, refresh, retry, and the empty state with synthetic data.

## Patient appointment navigation highlight

- The Upcoming and History pages highlight only My appointments. The browser regression reproduced the duplicate highlight on the previous bundle and passed after the fix. Frontend lint and production build also passed.

## Patient and staff portal redesign verified on 2026-12-16

- Both portals use a shared Bootstrap visual system, role-aware desktop and mobile navigation, consistent status indicators, and reusable loading, retry, and empty states. Patient home starts a draft directly and gives the next booking and pending actions priority. Request details show progress, preserve proposal deadlines and emergency guidance, and link supported server errors to the relevant inputs when a draft is reopened.
- Staff monitoring now shows priority counts, a compact filter form, and a responsive table with patient and resource details. Returning from an appointment restores the previous search, filters, and page. The shared styles also cover insurance review and administrator reminders.
- Browser traces from the previous and final production builds both recorded five dashboard reads for patient home and two for staff home. Reapplying an unchanged staff filter sent zero result reads in both builds. After a successful reschedule, original-booking reads decreased from one to zero. After recording attendance, triage reads decreased from one to zero. The existing detail reload and uncertainty and conflict recovery still use live reads.
- Frontend lint, production build, and both headless browser suites passed. The portal suite used a local synthetic fixture, including 320px, tablet, and desktop checks, keyboard focus, server field errors, emergency guidance receipt, proposal expiry, rescheduling, staff search and attendance, and administrator role and reminder validation. All 159 targeted Maven appointment, records, and JWT contract tests passed on disposable UTF-8 PostgreSQL with zero failures, errors, or skips. The database-query optimization remains deferred. [Task and verification plan](CURRENT_TASK.md)

## Frontend session restoration

- Successful patient and staff sign-ins store the access token in tab-scoped `sessionStorage` after checking the account's portal role. On refresh, the frontend waits for `GET /api/auth/me` before opening protected routes and uses the current roles from that response. A temporary verification failure offers retry and sign-out.
- Logout, expiration and HTTP 401 for the current token clear it from memory and session storage. HTTP 403 continues to report denied access while preserving the session. [Authentication requirements](SPECIFICATION.md)
- Frontend lint, production build and the headless browser regression passed. The browser test uses a local fixture API to verify reload, route protection, role changes, logout, expiration and HTTP errors. Run `npm run test:auth` in `frontend` with Edge or Chromium installed. Set `CHROME_BIN` for a custom executable location.

## Clinical input validation before triage

- Spring Boot now rejects blank reasons and blank entries in submitted chronic conditions, medications, and allergies using the same whitespace rules as FastAPI. Ordinary invalid submissions persist field-level errors and skip scoring and scheduling. Incomplete drafts still save, optional collections retain their null and empty values, and T5 still returns guidance and referral when clinical fields are invalid.
- Staff retry applies the same clinical checks to stored intake. An invalid historical request receives HTTP 400 with structured field errors and a message for the staff screen. The appointment and assessment remain pending with their existing audit history. Authorization, revisions, consent guards, and the T5 retry block still apply.
- The full Maven suite ran with disposable PostgreSQL and reported 521 passes, zero failures or errors, and one opt-in live FastAPI smoke test skipped. That smoke test passed in a separate run with the local FastAPI service running. All 132 PostgreSQL appointment API cases and six FastAPI tests passed. The additional 15-case focused run covered draft round trips, correction and resubmission, T5, consent, and historical retries. The saved model SHA-256 matched the documented artifact. [Task](CURRENT_TASK.md)

## Appointment overlap filter and planned-service recovery

- Appointment search excludes overlaps with the patient's confirmed bookings and applicable live holds before ranking. The final locked availability check uses the same confirmed-booking rule. A PostgreSQL regression verifies that an overlapping start with a different nurse and room is skipped, and the adjacent slot receives a hold on the first search.
- Planned services with no available slot move to `AWAITING_PROPOSAL`. Patients can use the existing alternative action for those requests and older planned services stored as `VALIDATED`. The appointment API tests verify that the action creates a hold once a slot opens and rejects the action for a consultation awaiting consent.
- All 127 PostgreSQL appointment API cases passed. The final focused Maven run passed all 121 scheduling, API, and triage tests with PostgreSQL enabled. Frontend lint and build passed. A component rendering check verified the alternative action across seven status and visit-type combinations. [Task](CURRENT_TASK.md) · [Appointment workflow](APPOINTMENT_WORKFLOW.md)
- The broad Maven run used the earlier triage test configuration and reported 17 context startup errors. The affected suites passed when rerun with the updated fixture.

## Patient identity on staff appointment screens

- Recent appointments, filtered and paginated results, and appointment details show the patient's current full name and patient ID to authorized staff and administrators. Staff triage retry returns the same identity fields. A missing patient record leaves the appointment and its ID visible with “Name unavailable.” Patient-facing responses keep their existing shape.
- The monitoring service fetches names for the distinct patient IDs on the requested page in one repository call. Counts and empty pages skip the lookup. Single appointment details reuse the existing lookup by patient ID. Existing ordering, pagination, authorization, and draft privacy are preserved. This change required no schema migration.
- All six focused PostgreSQL API cases passed, including page-scoped lookups, role checks, the missing-name fallback, and triage retry. Frontend lint and build passed. Headless Edge verified recent and filtered results, detail navigation, and long names and IDs at mobile width using disposable PostgreSQL. [CURRENT_TASK.md](CURRENT_TASK.md)
- The full Maven suite completed against disposable PostgreSQL with 513 passes, zero failures or errors, and one skip. The opt-in live FastAPI smoke test requires `PORTAL_TRIAGE_SMOKE_URL`, which was unset for this run.

## Spring Boot FastAPI triage integration verified for local demos

- Added a `RestClient` adapter behind `TriageEngine`. Explicit selection under the active `dev` profile uses loopback FastAPI with 500 ms connect and 2,000 ms read defaults. The mock remains the default. The adapter sends only clinical input fields, preserves nulls and empty lists, and routes HTTP failures and invalid scores to the existing pending-review audit reasons. [Local setup](ai-triage/api/README.md)
- Verified over live HTTP that Spring Boot received a score of 45 from the saved Random Forest, bypassed FastAPI for a T5 referral, persisted pending review during an outage, and returned the mock score of 50 after switching engines. The model and dataset SHA-256 hashes match the previous verification. [Bundle and model provenance](ai-triage/model/random_forest_text_age/README.md)
- All 513 Maven tests and six FastAPI tests passed. The Maven run included all 123 PostgreSQL appointment API cases and 29 adapter and engine-selection cases. Competing submissions scored once each, and HTTP errors, malformed scores and timeouts created no proposal or reservation. Submission calls the engine before acquiring proposal holds. Staff retry keeps the patient lock while waiting for the response.
- The integration is limited to local synthetic data. The bundle identified zero of 199 validation emergencies. Clinical approval, production privacy controls and persisted per-attempt model-version auditing remain outside this demo.

## Random Forest FastAPI demo verified

- Added a local `POST /predict` endpoint that loads the saved text-plus-age bundle once at startup. The API accepts Spring Boot clinical input fields, validates medication consistency and returns only the integer `urgencyScore` using the fixed mappings 15, 45, 70 and 90. Invalid input and inference failures return sanitized HTTP 422 and 503 responses. [Startup, example request and tests](ai-triage/api/README.md)
- Passed all six API test methods with the pinned dependencies and all 12 targeted Maven triage tests. Verified the documented cough example on `127.0.0.1:8000` and confirmed rejection of both medication contradictions and malformed JSON. Checked the saved bundle and CSV against their pre-implementation SHA-256 hashes.
- Restricted the endpoint to local synthetic demos because the model correctly identified zero of 199 validation emergencies. This work covered inference only, with no retraining or application integration.

## Random Forest text-plus-age bundle verified for synthetic demos

- Reproduced the selected fit once and saved the fitted classifier, preprocessing, ordered feature indices and class mapping in `bundle.joblib`. The reproduced fit matched all 16 reference confusion matrix cells and all eight recorded short-input predictions. [Bundle](ai-triage/model/random_forest_text_age/bundle.joblib)
- Reloaded the bundle in a fresh Python process and matched all 798 validation predictions and all eight synthetic probes. Checked Spring Boot field names, missing or null optional fields, empty lists, visit types and medication consistency. All 12 targeted `TriageValueObjectsTest` tests passed. The CSV, test groups and application APIs were outside the export work. [Bundle guide](ai-triage/model/random_forest_text_age/README.md)
- The bundle is restricted to synthetic demos. Validation macro F1 was 0.5445, with 7 false emergencies among 599 non-emergency cases and zero correctly classified emergencies out of 199. Of the missed emergencies, 67 were classified as SOON and 132 as URGENT.

## Random Forest triage feature comparison verified

- Compared text only, text plus age and the existing full feature set on the original 2,403 training and 798 validation rows from 36 and 12 scenario groups. Reproduced every cell of the full-feature validation matrix. Verified the Spring Boot field mapping, missing optional fields and medication validation. The source CSV remained intact and test groups stayed outside preparation and inference. [Executed notebook](ai-triage/notebooks/triage_random_forest_feature_comparison.ipynb)
- Validation macro F1 was 0.4758 for text only, 0.5445 for text plus age, and 0.4395 for the full baseline. False emergencies were 0, 7 and 55 out of 599 non-emergency records. The full baseline's false calls were concentrated in the severe mental-status group. Text plus age produced its false calls in the severe injury group.
- Every variant missed all 199 validation emergencies across the same three groups. Each sent 67 to SOON and 132 to URGENT. All eight short probes processed successfully. Text plus age is the strongest offline variant on this validation split, and the emergency errors preclude an integration recommendation. Verified five executed cells, 12 saved tables, all three matrices and all 12 targeted Maven tests.

## Triage CSV model comparison verified offline

- Executed one notebook comparing unweighted Random Forest and CPU XGBoost on the same 36 training, 12 validation and 12 test scenario groups. Verified the CSV SHA-256, no cross-split normalized intake matches, training-only preprocessing and the Java intake field mapping. Tested missing optional fields and portal medication rules. Duration stayed outside the predictors because its units were strongly associated with the training labels. [Executed notebook](ai-triage/notebooks/triage_csv_model_comparison.ipynb)
- Random Forest ranked first on validation with 0.4395 macro F1 and 55/599 false emergencies (9.18%). XGBoost reached 0.2714 macro F1 and 199/599 false emergencies (33.22%). Both missed all 199 validation emergencies. On the separate test split, Random Forest reached 0.6536 macro F1, detected 67/200 emergencies, sent 67 emergency cases to ROUTINE, and flagged 67/599 non-emergency cases as EMERGENCY.
- Both models processed all eight short synthetic inputs. Bare fever, headache and cough had no assigned expected band and produced no EMERGENCY predictions. The five examples with scripted labels produced two mismatches per model. Verified seven notebook code cells, 19 saved tables, three confusion matrices, and all 12 targeted Maven tests. The CSV, existing bundle, FastAPI and Spring Boot were left unchanged.

## Demo FastAPI triage service verified

- Added the local synthetic `POST /predict` endpoint under `ai-triage/api/`. Startup checks the saved artifact hashes, compatible runtime, feature schema and class order, then loads the model and fitted preprocessor once per process. Successful responses contain only `urgencyScore` with fixed scores 15, 45, 70 and 90. [API guide](ai-triage/api/README.md)
- Matched portal medication validation. A true flag requires a nonempty list. A false flag accepts an omitted, null or empty list. Other optional inputs preserve the existing preprocessing distinctions. Invalid requests and inference failures return sanitized HTTP 422 and 503 responses.
- Verified all 10 API tests with the pinned dependencies, including all four predictions, repeated requests, bad-bundle startup and error responses. The Uvicorn HTTP smoke test on `127.0.0.1:8000` returned the score-only response and rejected both contradictory medication cases. All 12 targeted Maven tests passed. The saved bundle stayed intact. The service used inference only, with zero frozen-test access or portal integration.

## AI triage workspace rename verified

- Renamed the active workspace to `ai-triage/` and grouped files under `data/`, `notebooks/`, `model/`, `scripts/`, `tests/` and `reports/`. The fitted model, transformer, metadata and feature helper are together in `model/`. Reserved `ai-triage/api/` for the FastAPI follow-up. [Workspace guide](ai-triage/README.md)
- Verified all 37 files byte for byte on the local branch `archive/offline-triage-before-ai-triage` at commit `de466a8584570d41ac68e60a84492dd2c5670fa4` before removing five obsolete experiment files and one Python cache from the active tree. The current branch and index were preserved. [Archive retrieval](ai-triage/README.md#git-archive)
- Regenerated the 800- and 5,000-record datasets in an isolated copy and matched their bytes, published SHA-256 hashes, and split assignments. The original ordered frozen bytes and saved predictions matched their hashes. Catalog provenance hashes were refreshed for documentation link edits. Verified both release validators, the narrative validator, all 10 Node tests, and all 12 targeted Maven tests. [Release manifest](ai-triage/data/v0.3-5000/manifest.json)
- Verified unchanged model and preprocessing hashes and exact prediction parity for 30 smoke cases and three validation cases. The five active notebooks retain their saved outputs. The moved smoke notebook ran from its new directory, and the frozen evaluation notebook rebuilt its report from saved predictions. The verification used inference only and left the model and application code intact.

## T5 mandatory emergency override verified in demo mode

- Added a versioned provisional warning check to appointment submission. Clearly scoped denials preserve the normal path, and recognized warnings with uncertain wording trigger immediate patient guidance and `REFERRED_TO_CLINICAL_STAFF`. This path runs independently of ML, consent and booking validation outcomes, and blocks automatic scheduling and staff retry. Ordinary referrals and booking workflows keep their existing paths.
- Added seven nullable appointment audit columns for the decision, reason, criterion identifier and version, decision time, referral time and first guidance presentation. The owner-only receipt records the first portal presentation under the existing patient lock. Staff see the audit in appointment details even when there is no triage assessment. The demo handoff uses the existing staff monitoring queue.
- Verified concurrent submissions and alternative requests, stale proposal acceptance, retry with a low prior score, reservation preservation on blocked rescheduling, and patient and staff access boundaries. All 481 Maven tests passed against disposable PostgreSQL 18.6. Frontend lint and build passed, and headless Edge verified submission guidance, revisiting the details, receipt persistence and staff audit display.
- `PORTAL_DEMO_EMERGENCY_OVERRIDE` defaults to false. Clinical approval is pending for the warning criteria, guidance and operational handoff. [CURRENT_TASK.md](CURRENT_TASK.md)

## One-time weighted XGBoost frozen test evaluation verified

- Verified the saved bundle and the frozen tail hash, then scored the 136 frozen records from six synthetic families in one inference batch. All 136 received predictions. The model, preprocessing and dataset remained unchanged. The evaluation used zero retraining or tuning. [Saved predictions](ai-triage/reports/triage_weighted_xgboost_frozen_predictions.json)
- Exact-band and balanced accuracy were both 37.50% (51/136 exact matches). Macro F1 was 0.3195, multiclass log loss was 1.8917, and macro one-vs-rest ROC AUC was 0.7709. EMERGENCY recall was 100% (34/34) and precision was 28.81% (34/118). [Executed notebook](ai-triage/notebooks/triage_weighted_xgboost_frozen_evaluation.ipynb)
- Under-triage was 1/136 (0.74%), a SOON-to-ROUTINE prediction. No EMERGENCY cases were downgraded. Over-triage was 84/136 (61.76%), all false EMERGENCY predictions. These comprised 32 ROUTINE, 25 SOON and 27 URGENT records, or 82.35% of non-emergency test records and 71.19% of the model's EMERGENCY predictions.
- Verified hand-counted metric fixtures and independently reconciled the reported results from the saved predictions without another inference run or frozen read. All 12 targeted `TriageValueObjectsTest` tests passed. Results describe this small, family-grouped synthetic test.

## Weighted XGBoost bundle and 30-case smoke test verified

- Reproduced the selected weighted XGBoost once on the original 3,888 training rows and matched all 16 reference confusion-matrix cells on 976 validation rows. Saved the fitted model, fitted preprocessing and metadata with artifact hashes. Reloaded the bundle and verified identical validation predictions. [Bundle metadata](ai-triage/model/bundle.json)
- Scored all 30 synthetic cases. Exact-band accuracy was 20/30 (66.67%), with seven false emergencies (three ROUTINE, two SOON and two URGENT) and zero runtime errors. Minimal inputs with `takingMedication` scored 10/10, mixed optional fields 7/10 and populated inputs 3/10. These case groups differ in narratives and variants, so the results do not isolate the effect of optional fields. [Executed notebook](ai-triage/notebooks/triage_weighted_xgboost_smoke_test.ipynb) · [Fixture](ai-triage/tests/triage_smoke_cases.jsonl)
- Verified all 30 predictions using a separate inference-only batch reload and passed all 12 targeted `TriageValueObjectsTest` tests. The published release and application code were unchanged. The experiment used no tuning or frozen test access.

## Targeted triage narrative and negation experiments verified

- Authored 36 training-only rewrites across 12 eligible variants in 11 families. Eighteen are hard negatives across ROUTINE, SOON and URGENT, and 18 are EMERGENCY narratives. Replaced repeated wording in memory, increasing distinct training narratives from 1,330 to 1,366 while retaining 972 records per band. Verified catalog consistency, duplicate and leakage checks, and the three closest validation wording matches (maximum trigram Jaccard 0.054). [Training supplement (Git archive)](ai-triage/README.md#git-archive)
- Compared both experiments with the saved weighted XGBoost matrix on the same 976 validation rows. Rewrites alone reduced false emergencies from 189 to 183 and raised macro F1 from 0.6137 to 0.6315. EMERGENCY recall fell from 91.39% to 88.11%, overall downgrades rose from 105 to 115, and upgrades fell from 262 to 237. [Executed notebook (Git archive)](ai-triage/README.md#git-archive)
- Adding the negation feature raised EMERGENCY recall to 95.08% and reduced EMERGENCY-to-URGENT downgrades from 18 to nine versus the saved reference. False emergencies rose to 203, precision fell to 53.33%, macro F1 fell to 0.5962, and URGENT downgrades rose from 24 to 33. Overall downgrades fell to 102 and upgrades rose to 273. Each run sent three EMERGENCY rows to ROUTINE across one distinct shunt narrative and zero to SOON. Retained the saved model as the balanced offline candidate.
- Verified five executed notebook cells, six tables, seven negation fixtures and all 12 targeted `TriageValueObjectsTest` tests. The published dataset and application code remained unchanged. Both runs used fixed validation rows and training-only feature fitting, and the frozen test rows remained sealed. The validation comparison is exploratory.

## Weighted XGBoost validation error analysis verified

- Reproduced only the selected weighted XGBoost configuration using 3,888 training rows and scored 976 aligned validation rows. All 16 confusion-matrix cells matched the prior run. Verified six executed code cells, seven saved tables and all 12 tests in `TriageValueObjectsTest`. The release was read through the development boundary and the 136 frozen test records were left sealed. The dataset and application code were unchanged. [Executed notebook](ai-triage/notebooks/triage_weighted_xgboost_error_analysis.ipynb)
- Reviewed 189 false EMERGENCY predictions across 76 distinct normalized narratives. Actual bands were ROUTINE (88), SOON (45) and URGENT (56). All three severe EMERGENCY-to-ROUTINE rows share one cerebrospinal fluid shunt narrative. There were zero EMERGENCY-to-SOON and 18 EMERGENCY-to-URGENT downgrades. EMERGENCY precision was 54.13% and recall was 91.39%.
- Recommended independently authored hard negatives and more varied severe accounts within eligible training families, followed by a small clause-scoped negation feature experiment. The findings come from grouped synthetic validation, where repeated wording limits case diversity. The recommendations preserve the held-out families and report both record and distinct narrative error counts.

## Balanced offline triage model review verified

- Reviewed all eight configurations using saved validation outputs. Weighted XGBoost ranked first under the approved balance rule, with 91.39% EMERGENCY recall, 0.6137 macro F1, 24 URGENT downgrades, and 105/976 overall under-triage. The recall-first Random Forest remains a comparison point. [Balanced model review](ai-triage/reports/TRIAGE_BALANCED_MODEL_REVIEW.md)
- Weighted XGBoost had 189 false EMERGENCY predictions, versus 128 for the Random Forest baseline and 288 for the recall-first Random Forest. All three had three severe EMERGENCY-to-ROUTINE downgrades and no EMERGENCY-to-SOON downgrades. Reconciled the four saved confusion matrices and documented where false-positive detail is unavailable.
- Verified all eight metric summaries against the saved counts. No models were retrained, no predictions rerun, and the dataset and frozen test set were not accessed. The recommendation remains limited to synthetic validation.


## Offline triage optimization verified

- Executed all eight fixed CPU configurations in Jupyter. Both historical baselines reproduced on the existing 976-row validation split. Ranking used EMERGENCY recall, fewer URGENT downgrades, then macro F1. [Executed optimization and error review (Git archive)](ai-triage/README.md#git-archive)
- Random Forest with depth 24, minimum leaf size 2 and severity weights ranked first. Versus its baseline, EMERGENCY recall rose from 90.57% to 93.85%, URGENT downgrades fell from 34 to 11, and overall under-triage fell from 150 to 76. The trade-off was lower macro F1 (0.6125 to 0.4923), lower EMERGENCY precision (63.32% to 44.29%), and more false EMERGENCY predictions (128 to 288). EMERGENCY-to-ROUTINE downgrades stayed at three.
- XGBoost with weights alone led its family on the agreed ranking, with 91.39% EMERGENCY recall, 24 URGENT downgrades, 105 overall downgrades, and 0.6137 macro F1. The highest macro F1 overall was the XGBoost baseline (0.6710). The high-urgency error review documented corrected, new and remaining downgrades and distinguished corrections that became over-triage.
- Verified matrix totals and rate calculations, hand-counted fixtures, saved notebook outputs, read-only release validation, and all 12 targeted Maven tests. The source and frozen-test digests match, with the 136 frozen records used for integrity checks only. No application code changed. These are synthetic validation results.


## Offline triage classifier comparison verified

- Trained Logistic Regression, Random Forest and CPU XGBoost once on the same 3,888-row training split using the verified sparse preprocessing. Compared all models on 976 validation rows. The executed notebook includes per-band precision and recall, macro F1, confusion matrices, and under-triage counts and rates. [Executed comparison (Git archive)](ai-triage/README.md#git-archive)
- Random Forest is the offline candidate under the agreed ranking, with 23 EMERGENCY and 34 URGENT downgrades, 62.40% accuracy, 0.6125 macro F1, and 150 of 976 under-triaged. XGBoost had higher accuracy (67.83%) and macro F1 (0.6710) and fewer downgrades overall (141), with 25 EMERGENCY and 35 URGENT downgrades. Logistic Regression had 62.60% accuracy, 0.6293 macro F1, and 223 downgrades overall.
- Verified metric calculations against all three confusion matrices and hand-counted fixtures. Read-only release validation and all 12 targeted Maven tests passed. Dataset and frozen test checksums match. The 136 frozen rows were used only for integrity checks, and no application code changed. The comparison uses grouped synthetic validation and does not establish independent or clinical performance.


## Offline triage preprocessing verified

- Executed the Scikit-learn notebook in a fresh Python 3.12 kernel. Word unigram and bigram TF-IDF, one-hot schema states, and scaled age and history counts produce 17,489 sparse columns. The matrices retain 3,888 training, 976 validation, and 136 frozen test rows, with the four-class urgency band held separately. [Executed notebook](ai-triage/notebooks/triage_preprocessing.ipynb)
- Verified training-only document frequencies and numerical moments, and unchanged fitted state after held-out transforms. Fixtures cover negation, unknown categories, and null, empty, and false distinctions. Structured duration and its presence flag remain outside the predictors because all 59 populated development values occur in one band.
- Notebook checks, read-only release validation and all 12 targeted Maven score tests passed. Source and frozen test checksums and family assignments match the verified release. No model was trained and no application code changed.


## 5,000-record synthetic triage release verified offline

- Generated the separate seed-42 release with 1,250 records per urgency band, split into 3,888 training, 976 validation, and 136 frozen test records. The original and frozen subset checksums matched, family assignments were preserved, and all 14 flagged variants were excluded. [Release and reproduction commands](ai-triage/data/v0.3-5000/README.md)
- Reused the 800 existing drafts, retained 56 eligible inherited patient-language drafts and authored 847 additional narratives. The 4,864 development records cover 1,703 distinct narratives across 88 families and 144 variants. Verified record uniqueness, the three-record wording reuse cap, required schema and context, and reproducibility. The closest train–validation lexical match was 0.075 and involved distinct clinical fact patterns. [Validation report](ai-triage/reports/v0.3-5000/validation-report.json)
- Executed the compact notebook in a fresh kernel and checked five cells, eight tables, and three charts. Structured duration was available for 59 development records. All 10 existing offline tests, four release rejection fixtures, and 12 targeted Maven score tests passed. No models were trained and no application code changed. [Executed notebook](ai-triage/notebooks/triage_eda_v0.3.ipynb)


## Synthetic triage v0.3 narrative expansion in progress

- The approved 200-narrative pilot is unchanged. Added 600 new drafts in six batches, reaching 800 drafts across 32 unflagged variants. The remaining 142 unflagged variants need 3,550 drafts. All 14 flagged variants remain on hold. [Batch validation report](ai-triage/reports/NARRATIVE_POOL_VALIDATION_V0.3.md)
- Checked new batch anchors and reviewed wording flagged by the fact-cue screen. The read-only validator and seven rejection fixtures passed. Across 150,000 train–validation wording pairs the maximum lexical similarity was 0.075, and the closest clinical look-alikes were reviewed. Independent clinical and editorial review remains pending.
- The original 800-record dataset and ordered 136-record frozen test subset matched their recorded checksums. No final dataset was generated, no models were trained, and no application code changed.


## Synthetic triage v0.3 narrative pilot verified

- Flagged 14 variants for clinical review and documented look-alike families and partition boundaries. The proposed scores and frozen test records were preserved. [Catalog review](ai-triage/reports/CATALOG_V0.3_REVIEW.md)
- Authored a 200-narrative pilot for eight variants, with 25 drafts per variant. The read-only audit and six rejection fixtures passed. No normalized duplicate, complete rationale copy, or explicit leakage was detected. The highest overlap across 10,000 train–validation wording pairs was 0.032. The original dataset and test subset digests matched. [Narrative validation report](ai-triage/reports/NARRATIVE_POOL_VALIDATION_V0.3.md)
- The 10,000-record release remains pending. The other 180 development variants need at least 4,500 additional drafts, followed by independent narrative review and adjudication of the held labels. The existing schema and application implementation were preserved.


## Synthetic triage expansion catalog ready for review

- Drafted catalog v0.3 with 64 new families across 15 clinical domains. Combined with the 36 inherited families, the proposal covers 100 families and 200 variants, with 74 training, 20 validation and six frozen test families. Checked score bands, visit-type coverage, and normalized wording overlap. [Catalog v0.3](TRIAGE_SCENARIO_CATALOG_V0.3.md)
- Verified the original 800-record release and its 136 ordered test lines against their existing SHA-256 digests. Reviewed the closest catalog fact patterns and documented the distinctions for reviewers. Clinical review and narrative-level overlap checks are pending.
- Documented a separate, deferred independent evaluation dataset with independent authorship, adjudication and a sealed release. Dataset generation awaits catalog review. [Future evaluation task](ai-triage/reports/INDEPENDENT_EVALUATION_TASK.md)


## Synthetic triage exploratory analysis verified

- Executed the offline Jupyter notebook in a fresh Python 3.12 kernel. Verified all 10 code cells, 21 tables and 5 charts. Explored 528 training and 136 validation records, and used the 136 grouped test records only for release integrity. The read-only validator passed and the dataset and test checksums were unchanged. [Executed notebook (Git archive)](ai-triage/README.md#git-archive)
- Found 120 normalized narratives across 664 explored records and 320 records whose intake wording exactly matches the normalized scenario rationale. Explicit label and catalog ID checks found zero hits. Negation, third-person wording, and reported duration showed shifts by urgency band and partition. These observations reflect a small synthetic catalog.
- Recommended approximately 100 reviewed families for a 10,000-record release, richer independently authored narratives, and explicit coverage of negation and context. The proposal preserves the six original test families and all 136 test records. Dataset generation, model training, and application changes are outside this analysis.


## Synthetic triage dataset verified offline

- Implemented the standalone generator and validator using catalog v0.2. The seed-42 release contains 800 JSONL records, 200 per urgency band, across 36 families and 72 variants. Families remain intact across the 528 train, 136 validation, and 136 test records. Both visit types appear in each band and partition. [Offline dataset and commands](ai-triage/README.md)
- Verified clinical context and medication tuples, nullable fields and arrays, score and catalog alignment, normalized uniqueness, explicit label leakage checks, and cross-partition narrative overlap. A second run reproduced the dataset and report byte for byte. Remaining class-concentrated wording and unsupported cases are documented. [Validation report](ai-triage/reports/v0.2-800/validation-report.json)
- All 10 offline generator and validator tests and 12 targeted Maven urgency value-object tests passed. Clinical review and representative evaluation remain required for operational use. No models were trained and no backend or frontend code changed.


## Temporary proposal holds

- PostgreSQL stores a temporary `ResourceReservation` with each new proposal. The hold lasts up to 30 minutes by default and ends no later than slot start. Live holds block overlapping exclusive resources and offers for the same patient. Facilities remain shared. At the deadline, availability opens immediately and scheduled cleanup clears the expired proposal.
- Acceptance promotes the original hold ID. Rejection releases a live hold. Expired accept, reject, and reschedule actions commit the expiry and request reset before returning HTTP 409. A failed reschedule preserves the original booking.
- Candidate retries run in separate service transactions with patient-first advisory locking and reuse the triage engine outcome for the request. Each failed attempt rolls back before the next search starts. Legacy reservations and offers use the existing booking path with the new availability checks.
- The patient portal displays the deadline, stops offering acceptance at expiry, and lets the patient request a fresh proposal. It displays the deadline in the rescheduling comparison as well. [CURRENT_TASK.md](CURRENT_TASK.md) · [SPECIFICATION.md](SPECIFICATION.md#9-scheduling-proposals-and-reservations-sch)
- All 452 Maven tests passed against disposable PostgreSQL 18.6, with zero failures, errors, or skips. The tests cover competing proposals, exact expiry and cleanup, acceptance races, rollback, and preservation of the original booking after replacement expiry. Frontend lint and build passed. Headless Edge verified the deadline with a 20-second configured hold, fresh proposal and acceptance, and expired replacement behavior including HTTP 409 and the saved original booking.
- A separate PostgreSQL restart check verified legacy proposal acceptance and persistence of an active hold across application restarts.
- Follow-up tests raced a held reschedule against cancellation and expiry cleanup, and raced two requests from the same patient with separate room and nurse allocations. Both cases preserved consistent bookings and holds. Slot generation excluded overlapping offers and allowed adjacent slots.
- Verified the in-place upgrade from `fe1abe6` on disposable PostgreSQL 18.6 using the existing Hibernate schema-update configuration. The new version added four nullable hold columns and preserved legacy appointment, reservation, and allocation data exactly. The upgraded application accepted a pre-upgrade offer and created and confirmed a new held offer.
- All 456 Maven tests passed in the follow-up run, with zero failures, errors, or skips. Frontend lint and build passed. [CURRENT_TASK.md](CURRENT_TASK.md)

## Administrator dashboard and reminder settings verified on 2026-12-11

- Added an admin-only Bootstrap dashboard at `/admin` with the saved reminder lead time or an unset state and a link to the existing staff appointment dashboard. Saving uses the existing API and accepts whole numbers from 1 through 90 calendar days.
- The form keeps the saved configuration visible during edits and blocks repeat submissions while saving. After an uncertain save, it reads the current setting before allowing another write. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed, along with all 32 targeted Maven reminder, records, and JWT tests. Headless Edge checks through Vite and Spring Boot with disposable PostgreSQL verified unset and saved configurations, both boundaries, invalid input, a lost response and retry, admin-only access, staff monitoring navigation, and keyboard and responsive layouts.

## Staff dashboard and workflows verified on 2026-12-11

- Added interactive status cards, a recent appointment list, exact identifier search, and paginated status and visit-type filters. Staff appointment responses reuse the existing lookup for assigned facility, clinician, and room names. Office staff and administrators can open appointment details through the shared portal layout.
- Added triage assessments and ordered audit history, pending triage retry, and confirmed booking attendance actions. Appointment writes send the exact displayed revision and refresh saved data after a conflict. The office staff insurance queue supports one verification or rejection with a patient-facing reason. A competing decision reloads the saved result and removes the item from the pending list on return.
- Frontend lint and build passed. All 131 targeted Maven appointment, records, and JWT tests passed, including resource names in staff list and detail responses. Headless Edge checks through Vite, Spring Boot, and disposable PostgreSQL 18.6 verified role restrictions, dashboard filtering and pagination, protected links, resource names, attendance timing, stale and successful triage retry, a simulated still-pending retry, insurance concurrency, keyboard focus, and responsive layouts. [CURRENT_TASK.md](CURRENT_TASK.md)

## Patient draft deletion verified on 2026-12-11

- Patients can delete never-submitted drafts from the request list or detail page after confirming. The list refreshes after deletion, and the dashboard fetches fresh pending counts on return. Submitted requests retain their history even when reopened as drafts.
- The owner-only API checks the exact saved revision and removes the draft and owned collection rows in one PostgreSQL transaction. Tests verified rollback and races against another delete, a draft edit, and submission.
- Frontend lint and build passed. Headless Edge verified confirmation and cancellation, a pending delete, stale-revision recovery, dashboard count refresh, and protection of reopened drafts. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 64 focused tests and all 444 Maven tests passed using disposable PostgreSQL 18.6, with zero failures, errors, or skips.

## Optional doctor and facility selection verified on 2026-12-11

- Patients can choose an active doctor or facility, or leave either preference open. The existing IDs and scheduling priorities apply. Nurses and rooms are assigned automatically. The picker preserves saved values when a catalog cannot load and leaves the existing time controls and saved time precision intact.
- Proposals and booking details display names from the actual assignments. Older bookings can still show the names of inactive resources. PostgreSQL stores optional staff specialization, and dev seeding fills only missing specializations for matching demo doctors.
- Frontend lint and build passed, and all 436 Maven tests passed with zero failures, errors, or skips using disposable PostgreSQL 18.6. A focused API rerun covered inactive historical assignments. Headless Edge checks verified catalog failure and retry, independent preference changes, exact time preservation, and rendered names in a proposal and its confirmed booking. [CURRENT_TASK.md](CURRENT_TASK.md)

## Appointment time preferences verified on 2026-12-11

- Added a responsive time-window selector to the appointment draft form. Any time maps to 09:00–17:00, Morning to 09:00–12:00, and Afternoon to 12:00–17:00 in clinic-local time. Custom time shows the existing start and end inputs.
- Presets use the existing `preferredStartTime` and `preferredEndTime` fields. Saved ranges reopen in the matching preset or as Custom time. Incomplete drafts, untouched time precision, and existing date, doctor, and facility preferences are preserved.
- Frontend lint and build passed. All 141 targeted appointment API and scheduling tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge checks verified each preset’s saved values, draft reloads, partial and precise custom ranges, responsive and keyboard behavior, and proposal generation after submitting Morning.

## Patient dashboard verified on 2026-12-10

- Patient home now shows a personalized welcome and a prominent Request Appointment button that opens the existing request workflow. Clickable Bootstrap cards summarize upcoming bookings, requests needing action, the latest insurance submission, and total notifications. The dashboard also shows the next appointment, three prioritized actions, up to three recent notifications, and quick links.
- Five authenticated reads load in parallel through the existing Axios client. Each section handles its own loading, empty, and error states. Retries fetch only the affected data, and leaving the dashboard cancels active reads. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 121 targeted Maven appointment, records, and JWT tests passed. Headless Edge checks used Vite, Spring Boot, and disposable PostgreSQL 18.6 with synthetic accounts. They verified API-derived counts, sorting and links, mobile and desktop layouts, keyboard focus, independent loading and retry, and isolation through sign-out, expiry, and role changes. The empty insurance response and browser expiry were simulated.

## Patient profile, records, and notifications frontend verified on 2026-12-10

- Added patient-only Profile, Records, and Notifications pages within the shared Bootstrap layout. The profile shows identity fields as read-only and saves the patient phone, complete address, and complete emergency contact in one request.
- Patients can submit insurance and track pending, verified, or rejected submissions. Corrections create a new submission. Member and group numbers appear on detail only. Read-only bills preserve exact decimal amounts and currency codes. Lab report details render results as plain text with line breaks.
- The notification feed follows the server’s order and page counts. It refreshes from page one and links to the relevant owned appointment or insurance submission, including both bookings for a rescheduled appointment. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 31 targeted Maven records, notification, and JWT tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge checks through Vite and Spring Boot verified contact validation and persistence, insurance review outcomes, precise amounts and literal lab text, feed pagination and links, ownership and staff denial, retry and session expiry handling, and keyboard and responsive layouts.

## Patient booking frontend verified on 2026-12-10

- Added patient-only Upcoming and History views under My appointments. They preserve the server’s order and link to the shared appointment detail page for clinic-local slots, booking references, cancellation reasons, and lifecycle dates.
- Patients can confirm cancellation with a reason or review an existing same-type proposal and confirm a reschedule. The UI sends the exact displayed revisions and uses the saved results. The original and replacement link to each other immediately after rescheduling. The original retains its replacement link on later reads.
- Booking conflicts and uncertain responses reload the saved records before another attempt. Rescheduling refreshes both records and requires the patient to review and confirm again. The Spring Boot APIs continue to enforce ownership, the cutoff, availability, and atomic reservation changes. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 94 patient appointment API tests and 14 JWT acceptance tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge checks through Vite and Spring Boot verified cancellation and cutoff, both exact reschedule revisions, the resulting lists and links, an overlapping proposal, stale original and replacement revisions, recovery after a lost cancellation response, role and ownership checks, and mobile, desktop, and keyboard navigation.

## Patient appointment request frontend verified on 2026-12-10

- Added patient-only request list and detail views inside the shared Bootstrap portal layout. Patients can create and save incomplete drafts, open saved requests through direct links, submit current edits, and reopen invalid requests under the original reference.
- The draft form supports all five visit types, optional clinical data for planned services, and separate information confirmation and automated triage consent. Full draft replacements preserve unanswered and explicitly empty lists, optional resource and preference fields, and clinic-local date and time values.
- Request details display saved validation errors and workflow status, active proposals, and booking information. Proposal actions send the current detail revision and reload the saved request after HTTP 409. The frontend uses the existing patient APIs and authentication. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 94 patient appointment API tests and 14 JWT acceptance tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge smoke tests through Vite and Spring Boot covered incomplete drafts, all visit types and consent answers, HTTP 200 validation and correction, rejected saves and duplicate-action protection, a real stale revision followed by an alternative and booking, patient ownership, staff denial, and keyboard and responsive layouts.

## Separate patient and staff sign-in verified on 2026-12-10

- Added `/login/patient` for patients and `/login/staff` for office staff and administrators. Both pages use the shared Bootstrap form and layout. The root and legacy `/login` lead to patient sign-in for signed-out users. Protected links choose the appropriate login and restore the destination when the account has access.
- The shared Axios client and authentication Context check the roles from `/api/auth/me` before activating the bearer token. A mismatch leaves the user signed out and points to the other login. Leaving the form cancels pending sign-in. Sign-out, expiry, and authenticated 401 return users to the login page they used.
- Frontend lint and build passed, and all 14 Maven JWT acceptance tests passed. Headless Edge checks used the Vite proxy, Spring Boot, and disposable PostgreSQL 18.6 with synthetic accounts. They verified all allowed and rejected role combinations, cancellation after delaying the `/me` response, absence of bearer authentication and browser storage after rejection, deep links, reloads, sign-out, invalid credentials, a real API 403, and simulated expiry and authenticated 401. [CURRENT_TASK.md](CURRENT_TASK.md)

## Frontend authentication, routing, and layouts verified on 2026-12-10

- Reused the Vite React scaffold and connected sign-in to `POST /api/auth/login` and `GET /api/auth/me` through an Axios client. The token stays in memory and is cleared on sign-out, at JWT expiry, or on a 401 for the active token. Reloading requires sign-in. A 403 displays access denied and keeps the session.
- Added shared responsive Bootstrap layouts and protected landing pages for patients, office staff, and administrators. An administrator can open the staff section. On sign-in, an allowed deep link takes precedence over the default role landing page.
- `npm run lint`, `npm run build` (including TypeScript), and all 14 Maven JWT acceptance tests passed. Headless Edge smoke checks used Spring Boot and disposable PostgreSQL 18.6 with synthetic accounts for all three roles. They covered role navigation, direct links, sign-out, reload, invalid input and credentials, pending sign-in, a real API 403, empty browser storage, keyboard navigation, and mobile and desktop layouts. The browser test simulated a network failure, an authenticated 401, and the clock advancing past JWT expiry.
- Local development uses Vite’s `/api` proxy to Spring Boot on port 8080. Deployment assumes a shared origin with an SPA fallback. Feature screens and trained ML integration remain deferred. [CURRENT_TASK.md](CURRENT_TASK.md)

## In-portal reminders and alerts verified on 2026-12-10

- Administrators can save a shared lead time of 1–90 calendar days. The hourly job uses the existing clinic clock and runs reminders only on the exact due date for confirmed appointments, lab tests, and immunizations. Reminders start after an administrator configures the setting.
- The scheduler rechecks each appointment under its existing patient booking lock. PostgreSQL prevents duplicate notifications across concurrent runs. Cancelled or replaced bookings are ineligible for new reminders. A confirmed replacement uses its own booked date.
- Ordinary confirmation, cancellation, rescheduling, and final insurance decisions write portal alerts in the same transaction as the source change. An authorized patient feed returns only the patient's own notifications, with predefined text and minimal booking or decision information. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 124 focused tests and all 433 Maven tests passed with zero failures, errors, or skips against disposable PostgreSQL 18.6. The full run covered the clinic-local date boundary, duplicate protection, cancellation races, replacement reminders, and rollback when either a source write or alert write fails.

## Insurance, bills, and lab reports verified on 2026-12-10

- Patients can submit insurance details, track review status, and see a rejection reason when applicable. Active office staff can find pending submissions, verify coverage manually, and record one decision. PostgreSQL stores the decision, reviewer, and timestamp together. Competing decisions produce one committed result.
- Patients can list and view their own bills and lab reports through read-only APIs. Lab result text appears in detail responses. Insurance member and group numbers appear only in authorized detail responses.
- Dev startup seeds synthetic insurance, bills, and reports for the existing demo patients using deterministic IDs. Rerunning the initializer preserves the original rows and any decisions made through the portal. Record ingestion and profile changes remain pending. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 31 focused tests and all 423 Maven tests passed with zero failures, errors, or skips against disposable PostgreSQL 18.6. The tests verify ownership, office staff authorization, patient foreign keys, exact bill amounts, rollback and concurrent review, and repeatable dev seeding.

## Staff appointment dashboard and patient request list verified on 2026-12-10

- Active office staff and administrators can view submitted appointment counts, search by exact appointment ID, request reference, or booking number, and combine status and visit-type filters. PostgreSQL orders and paginates results using the full stored update timestamp. Staff detail and attendance routes treat current drafts, including reopened drafts, as unavailable.
- Staff triage views show the saved assessment, optional score and derived band, and ordered audit events. Retry reuses the existing triage and proposal services and checks the appointment revision after acquiring the patient booking lock. Concurrent requests for the same revision produce one engine attempt. Clinical handoff coordination remains pending.
- Patients can list their own incomplete drafts and submitted requests. Their summaries include applicable proposals and bookings and omit triage scores, bands, and assessment audit data. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 81 focused tests and all 410 Maven tests passed with zero failures, errors, or skips using disposable PostgreSQL 18.6. REST and PostgreSQL tests exercised draft and triage privacy, current account and role checks, timestamp precision, concurrent retry, and rollback after engine and database failures.

## Appointment lifecycle verified on 2026-12-10

- Patients can cancel a confirmed booking through the exact 24-hour cutoff. The appointment status and matching reservation release commit together. Upcoming appointments and history are owner-only, retain booked details and lifecycle metadata, and omit triage scores, bands, and audit history.
- Rescheduling uses an existing proposal for the same visit type and a non-overlapping future slot. The existing PostgreSQL locks cover the patient and both allocations. A successful swap confirms and reserves the replacement, links it from the original, and releases the original reservation in one transaction. A scheduling conflict preserves the original booking and replacement proposal.
- Office staff and administrators can record completion from slot start or a no-show from slot end. These actions retain the original reservation. Elapsed time alone leaves the booking status unchanged.
- PostgreSQL acceptance tests cover ownership, stale revisions, mismatched reservations, the cutoff and attendance boundaries, and conflicts with ordinary acceptance and competing bookings. Forced write failures verify rollback for cancellation, original-booking updates, and replacement confirmation. [CURRENT_TASK.md](CURRENT_TASK.md)
- The initial focused booking, security, and persistence suite passed all 134 tests. The final targeted rerun passed all 10 tests, and the final `mvn test` run passed all 389 tests with zero failures, errors, or skips using disposable PostgreSQL 18.6.

## Patient appointment booking verified on 2026-12-10

- Patients can accept or reject their own proposal, request an alternative, and read the confirmed booking. Replacements exclude the rejected interval before ranking and preserve urgency routing and planned-service bypass. Patient responses continue to omit triage scores, bands, and audit history.
- Confirmation and its matching reservation commit in one transaction. PostgreSQL locks serialize competing bookings for the same patient or exclusive resource. Acceptance rechecks the clock, resource availability, and patient overlap after acquiring the locks. An availability conflict commits the reset to `AWAITING_PROPOSAL` before HTTP 409.
- PostgreSQL tests verified races for a shared patient, doctor, nurse, or room, successful adjacent and shared-facility bookings, and rollback after a failed confirmation write. All 102 focused tests and all 362 Maven tests passed with zero failures, errors, or skips, using disposable PostgreSQL 18.6 where applicable. [CURRENT_TASK.md](CURRENT_TASK.md)

## Automatic patient appointment processing verified on 2026-12-10

- Patient submission now starts the existing mock triage automatically after successful validation for consenting consultations and follow-ups. Validation, assessment, and proposal or referral share the submission transaction. Planned services retain their direct proposal path and bypass triage.
- Patient API tests verified consent and authorization gates, engine failure and malformed scores, empty searches, urgency referral, and owner-only proposal access. Responses omit triage scores, bands, and audit history.
- PostgreSQL verified a single committed assessment and proposal after competing submissions and rollback of all three changes after a failed write. All 109 focused tests and all 346 Maven tests passed with zero failures, errors, or skips, using disposable PostgreSQL 18.6 where applicable. [CURRENT_TASK.md](CURRENT_TASK.md)

## Automatic proposal submission verified on 2026-12-10

- Successful planned-service validation and eligible triage completion or retry now submit the highest-ranked suitable proposal directly to the patient. The existing appointment transaction saves the proposal and advances to `AWAITING_PATIENT_RESPONSE`. Empty searches preserve the current workflow, including urgent same-day referral.
- Proposal submission enforces system-selected resources and the configured visit duration while preserving patient intake. The existing owned appointment response shows the active proposal and includes `doctorId` and `nurseId` when assigned. Patient-facing responses omit triage scores, urgency bands, and assessment audit data.
- PostgreSQL tests verified proposal persistence, competing writes, and rollback of the appointment and assessment. All 138 focused tests and all 337 Maven tests passed with zero failures, errors, or skips, including integration tests against disposable PostgreSQL 18.6. [PostgreSQL triage and proposal tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/triage/PostgresAppointmentTriageServiceTest.java)

## Urgency-based scheduling verified on 2026-12-09

- Scheduling reads the existing completed triage assessment for an eligible consultation or follow-up. ROUTINE keeps standard preference ranking. SOON ranks earliest suitable starts before preference ties and the result limit. URGENT searches only the remaining clinic-local day. EMERGENCY remains referred and skips scheduling. Validated lab, immunization, and procedure requests bypass triage and use standard scheduling.
- A successful empty same-day search moves an urgent appointment to `REFERRED_TO_CLINICAL_STAFF` through a guarded appointment transition. Tests verified referral after clinic closure, elapsed slots, and room conflicts even when tomorrow had openings. The completed assessment and audit remain intact. A failed write rolls back the referral.
- All 84 focused tests passed, including 5 new PostgreSQL urgency cases. The full `mvn test` run passed all 318 tests with zero failures, errors, or skips, including tests against disposable PostgreSQL 18.6. [PostgreSQL urgency tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/reservation/PostgresUrgencySchedulingTest.java)

## Automatic slot generation verified on 2026-12-09

- Added a read-only service that returns existing `AppointmentProposal` values for strictly future slots. It uses visit-type duration and resource requirements, the clinic's booking horizon, and a 15-minute grid anchored at clinic opening.
- The service discovers active facilities, their own active rooms, and the required active clinicians. It uses the existing availability checks for the entire slot and emits at most one candidate per facility and start time. Clinicians come from the shared pool because the catalog has no facility assignments for staff.
- Candidates are ranked by preferred facility, doctor, date, and full time-window match, followed by chronological and stable resource-ID order. The result limit is applied after ranking. Valid alternatives are returned when preferences cannot be met.
- All 27 focused tests passed, including 16 new service cases and 2 new PostgreSQL cases. The full `mvn test` run passed all 282 tests with zero failures, errors, or skips, including integration tests against disposable PostgreSQL 18.6. The generation test verified unchanged appointment and reservation state. [Slot generation tests](src/test/java/com/patientportal/application/appointment/SlotGenerationServiceTest.java)

## Resource availability checks verified on 2026-12-09

- Added a framework-independent check for one resource and one slot. It verifies activity and type, clinic hours, and full weekly schedule coverage. Adjacent periods can cover a slot, and a gap makes it unavailable. Rooms also require an active parent facility.
- Doctors, nurses, and rooms are exclusive. The PostgreSQL query returns active reservations for the exact resource type and ID, and the domain uses `TimeSlot.overlaps` for exact boundaries. Shared facilities require schedule coverage and skip reservation conflict lookup. PostgreSQL verified that a reservation for one room leaves a second room and the shared facility available for the same slot.
- All 34 focused tests passed, including 25 new domain cases and 2 new PostgreSQL cases. The full `mvn test` run passed all 264 tests with zero failures, errors, or skips against disposable PostgreSQL 18.6 where applicable. Capacity management and booking coordination remain deferred. [Resource availability tests](src/test/java/com/patientportal/domain/resource/service/ResourceAvailabilityServiceTest.java)

## Visit-type scheduling policy verified on 2026-12-09

- Added a framework-independent `VisitSchedulingPolicy` that returns the existing `ResourceRequirements` and a Java `Duration` for each of the five visit types. The policy uses the visit type alone and rejects missing input.
- The approved development defaults are 30 minutes for a consultation, 15 minutes for follow-up, lab, or immunization, and 45 minutes for a procedure. Every visit requires a room and facility. Consultation and follow-up require a doctor, lab and immunization require a nurse, and procedures require both.
- All 6 focused domain tests passed. The full `mvn test` run passed all 237 tests with zero failures, errors, or skips, including the existing integration suites against disposable PostgreSQL 18.6. Applying the policy to appointments and allocating slots remain deferred. [Visit scheduling policy tests](src/test/java/com/patientportal/domain/appointment/policy/VisitSchedulingPolicyTest.java)

## Demo resource initialization verified on 2026-12-09

- The startup runner seeds resources only when `dev` is explicitly active. The initializer uses the existing repositories to add two synthetic doctors, two nurses, two facilities, three rooms, and nine weekly schedules. It creates no clinician accounts.
- The initializer fills missing compatible fixtures and preserves existing data, including customized staff details, inactive resources, and configured empty schedules. It skips conflicting IDs or email addresses and their dependent fixtures.
- Resource seeding runs in one serializable transaction. PostgreSQL tests verified that a repeat run creates no duplicates and a late write failure rolls back the entire resource seed while preserving pre-existing data.
- All 9 focused tests passed, including 5 new PostgreSQL integration cases. The full `mvn test` run passed all 231 tests with zero failures, errors, or skips against disposable PostgreSQL 18.6 where applicable. [PostgreSQL demo initialization tests](src/test/java/com/patientportal/infrastructure/initialization/PostgresDemoResourceInitializerTest.java)

## Resource catalog and working schedule PostgreSQL persistence verified on 2026-12-09

- Added JPA entities, mappers, Spring Data repositories, and PostgreSQL adapters behind the existing facility, room, and schedule interfaces. PostgreSQL enforces the room-to-facility foreign key and one schedule per composite resource type and ID. Catalog updates preserve names and facility membership and reject stale reactivation.
- Working schedules preserve ordered weekly periods at nanosecond precision and distinguish a configured empty schedule from an absent one. Schedule saves validate clinician IDs and types through the existing Staff repository. Staff records and mappings are unchanged.
- PostgreSQL tests verified direct foreign-key and unique-key violations, rollback after a failed period write, and optimistic locking when overlapping transactions replace the same schedule. Only the winning periods persisted.
- All 42 focused cases passed, including 15 new PostgreSQL integration cases. The full `mvn test` run passed all 226 tests against disposable PostgreSQL 18.6 with zero failures, errors, or skips. Availability calculation, slot allocation, booking coordination, APIs, and production migrations remain deferred. [PostgreSQL resource tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/resource/PostgresResourceRepositoryTest.java)

## Resource catalog and working schedules verified on 2026-12-09

- Added immutable `Facility` and `Room` models. Rooms retain their facility ID, and deactivation preserves identity and membership. Doctor and nurse schedules reuse the existing `Staff` ID and derive their resource type from `StaffType`.
- Added immutable weekly working schedules keyed by resource type and ID. The domain accepts empty schedules, split shifts, and adjacent periods, and rejects invalid times and overlaps on the same weekday. Replacing periods preserves the resource reference and the original schedule.
- Added domain repository interfaces for facilities, rooms, and working schedules.
- All 27 focused domain cases passed. The full `mvn test` run passed all 211 tests with zero failures, errors, or skips, including the existing integration suites against disposable PostgreSQL 18.6. [Working schedule domain tests](src/test/java/com/patientportal/domain/resource/model/WorkingScheduleTest.java)

## Resource reservation PostgreSQL persistence verified on 2026-12-09

- Added a separate JPA entity, mapper, Spring Data repository, and PostgreSQL adapter behind the existing domain repository interface. PostgreSQL stores one allocation row per reservation and resource type. The framework-independent restoration factory validates stored state and restores immutable resource assignments.
- Reserved and released reservations round trip with exact slot, reservation, and release timestamps. The adapter preserves booking details, permits identical saves, and rejects attempts to remove or replace a stored release. Optimistic locking protects overlapping releases of the same reservation.
- The 30 focused tests passed, including 7 new PostgreSQL integration cases. The full `mvn test` run against disposable PostgreSQL 18.6 passed all 184 cases with zero failures, errors, or skips. Scheduling, availability, double-booking prevention, booking coordination, and APIs remain pending. [PostgreSQL reservation tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/reservation/PostgresResourceReservationRepositoryTest.java)

## Resource reservation domain verified on 2026-12-09

- Added the immutable `ResourceReservation` aggregate and a domain repository contract with `save` and `findById`. A reservation links to its appointment by ID and reuses `TimeSlot` and `ResourceType` to record one concrete ID per allocated type.
- Reservations require a future slot and at least one valid allocation. Release creates a new terminal state and retains the original booking details. The tests cover defensive copying, reservation and release time boundaries, and repeated release rejection.
- All 23 focused domain cases passed. The full `mvn test` run passed all 177 cases with zero failures, errors, or skips, including the existing integration tests against disposable PostgreSQL 18.6. [ResourceReservationTest.java](src/test/java/com/patientportal/domain/reservation/model/ResourceReservationTest.java)

## Mock triage orchestration verified on 2026-12-09

- Added internal start and retry operations backed by a deterministic engine that returns 50 from a visit-type-only input. Existing Appointment guards require a validated, consenting consultation or follow-up at entry.
- ROUTINE, SOON, and URGENT advance to `AWAITING_PROPOSAL`. EMERGENCY refers the appointment to clinical staff and retains its score in the completed assessment. Scheduling owns the same-day slot check for URGENT scores of 61–80 and the clinical referral fallback.
- Expected engine unavailability and invalid or missing scores move both aggregates to pending review with distinct audit reasons. Explicit retry keeps the assessment ID and appends audit entries. Unexpected errors propagate and writes to both aggregates share a transaction.
- A repeated start preserves the first assessment. PostgreSQL tests verified that overlapping starts can both score but commit only one assessment, and that a database write failure rolls back both aggregates.
- `mvn test` passed all 154 cases with zero failures, errors, or skips. The run included 27 new application cases, 5 new orchestration cases against disposable PostgreSQL 18.6, and the existing PostgreSQL and JWT suites. That increment verified triage through the internal entry point. [PostgreSQL triage tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/triage/PostgresAppointmentTriageServiceTest.java)

## Triage assessment PostgreSQL persistence verified on 2026-12-09

- Added a separate JPA entity, audit embeddable, mapper, Spring Data repository, and PostgreSQL adapter behind `TriageAssessmentRepository`. The domain restores immutable assessments and validates stored lifecycle and result consistency without invoking business transitions.
- PostgreSQL round trips all four assessment states, absent and zero scores, and ordered audit entries with exact timestamps. Updates append to the stored audit history. The tests verify optimistic locking for overlapping lifecycle and audit-only updates when callers load, change, and save in the same transaction.
- `mvn test` passed all 122 cases with zero failures, errors, or skips. This includes 8 new triage repository cases against disposable PostgreSQL 18.6 and 2 new restoration cases. Production database migrations remain pending.

## Conditional appointment validation and routing verified on 2026-12-09

- Information confirmation remains required for every visit type. Patient resource selection is optional at submission. Consultation and follow-up still require the existing clinical context. Planned services can omit it, and supplied clinical data is preserved and checked for inconsistencies.
- Consultation and follow-up require affirmative ML consent to start or retry triage. Otherwise valid requests with unanswered consent remain `VALIDATED`. Otherwise valid symptom-based requests with declined consent are saved as `REFERRED_TO_CLINICAL_STAFF`. Invalid submissions still persist as `INVALID` with their errors.
- Lab, immunization, and procedure requests bypass ML regardless of any supplied consent value. They submit as `VALIDATED` and can advance to `AWAITING_PROPOSAL` through the guarded domain transition. The patient API paths, DTOs, JWT and ownership checks, and PostgreSQL mappings are unchanged.
- Detailed service eligibility, clinical escalation beyond the consent-decline referral, audit changes, and system resource and slot allocation are deferred. The existing proposal resource check remains in place.
- `mvn test` passed all 112 cases against disposable PostgreSQL 18.6 where applicable, with zero failures, errors, or skips. This includes 25 added PostgreSQL cases and 3 added HTTP cases covering conditional validation, consent outcomes, and guarded routing. [Appointment integration tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PostgresAppointmentRepositoryTest.java) · [Appointment HTTP tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PatientAppointmentApiTest.java)

## Triage result simplified on 2026-12-09

- `TriageResult` now stores a required `UrgencyScore` and derives the band. Visit type, duration, and resource recommendations are deferred. The assessment lifecycle and audit rules are preserved.
- `mvn test` passed all 84 cases with zero failures, errors, or skips, including 37 triage domain cases and 47 existing cases. The appointment tests ran against disposable PostgreSQL 18.6. [CURRENT_TASK.md](CURRENT_TASK.md)

## Triage assessment domain completed on 2026-12-08

- Added the immutable `TriageAssessment` aggregate and domain repository interface. The assessment links to an appointment by ID and uses independent in-progress, pending-review, completed, and referred states.
- Added urgency and result value objects and ordered audit entries with enum events and reason codes. The tests cover every provisional score boundary, every allowed and rejected state-and-operation combination, immutable resource and audit data, and timestamp ordering.
- `mvn test` passed 87 cases with zero failures, errors, or skips. This includes 40 triage domain cases and the 47 existing appointment, PostgreSQL, JWT, and demo-profile cases. Persistence adapters, application orchestration, and AI integration remain outside this increment. [CURRENT_TASK.md](CURRENT_TASK.md)

## Patient appointment REST API completed on 2026-12-08

- Added five JWT-protected patient routes under `/api/patient/appointments` for creating, reading, replacing, submitting, and reopening an owned request. The routes reuse the application service and its ownership and validation checks.
- Drafts preserve missing values and null versus empty collections. Submission returns the saved status and field errors, and correction retains the original reference.
- Added structured appointment errors for invalid input, application access denial, not-found or other-patient requests, invalid state transitions, and optimistic-lock conflicts. Missing or invalid tokens and wrong roles use the existing security responses.
- `mvn test` passed 47 cases with zero failures, errors, or skips. The 12 new HTTP cases used signed JWTs and disposable PostgreSQL 18.6 for appointment storage. An injected exception verified the HTTP `409` response, and the existing repository suite verified real concurrent update rejection. [CURRENT_TASK.md](CURRENT_TASK.md)

## JWT verification findings resolved on 2026-12-08

- The Spring Security validator now requires `iat` and `exp`, rejects future issuance and nonpositive lifetimes, and enforces a maximum lifetime of 900 seconds. Exact expiry rejection is preserved.
- Demo patient, staff, and account seeding runs only when `dev` is an active Spring profile. Mocked runner tests verified no seeding with the default profile, `prod`, or fallback-only `dev`, and confirmed initializer calls under active `dev`.
- `mvn test` passed all 35 cases with zero failures, errors, or skips. The run included 14 JWT acceptance tests, 4 profile tests, and 17 appointment integration tests against disposable PostgreSQL 18.6. [CURRENT_TASK.md](CURRENT_TASK.md)

## JWT access-token migration completed on 2026-12-08

- Login issues HS256 access tokens with a 900-second lifetime. The stateless API accepts bearer headers and rejects tokens at their exact expiration instant. Configure `PORTAL_JWT_SECRET` externally with at least 32 randomly generated bytes encoded as Base64.
- The bearer authentication converter reloads the account and holder, retains `AuthenticatedUser`, and applies current roles. The tests verified HTTP 401 for invalid authentication, HTTP 403 for insufficient roles, and patient profile ownership.
- The session CSRF-token and logout routes were retired. The CSRF exemption applies to the bearer-only API. Client logout discards the token, and copies may still work until expiry while the account remains eligible.
- `mvn test` passed all 29 cases, with zero failures, errors, or skips. The 12 JWT acceptance cases used the real security chain with mocked account and holder repositories. The 17 appointment integration cases used disposable PostgreSQL 18.6. [CURRENT_TASK.md](CURRENT_TASK.md)
- A separate Spring bean-registration check confirmed that the demo-data runner is absent with the default and `prod` profiles and present with `dev`. The check did not invoke the runner or create demo accounts. [PatientPortalApplication.java](src/main/java/com/patientportal/PatientPortalApplication.java)

### Deferred production security improvements

- Verify deployment HTTPS, signing-key generation, storage and rotation, and token redaction in logs. Run an end-to-end JWT login and access check against disposable PostgreSQL with synthetic accounts.
- Keep the `dev` profile disabled in production. Base configuration still enables Hibernate schema auto-update. Scope auto-update to development and use versioned migrations in deployment. [Production security requirements](SPECIFICATION.md#deferred-production-security-improvements)

## Appointment submission validation completed on 2026-12-08

- The service saves successful submissions as `VALIDATED` and failed submissions as `INVALID` with errors from both existing validators. Reopening and correcting a request retains its original reference.
- Submission checks ownership against the authenticated patient and reloads the account by ID to verify its active status, holder type, holder ID, and current PATIENT role before changing the draft.
- `mvn test` passed all 17 cases against disposable PostgreSQL 18.6 using synthetic data, with zero failures, errors, or skips. The suite includes 12 new service acceptance cases and 5 existing persistence cases. Appointment storage uses PostgreSQL in these tests, and account and patient repositories are mocked. [CURRENT_TASK.md](CURRENT_TASK.md)

## Requirements review on 2026-12-08

Compared [SPECIFICATION.md](SPECIFICATION.md), [AGENTS.md](AGENTS.md), and [CURRENT_TASK.md](CURRENT_TASK.md) with the current Java source and test suite. The status below distinguishes implemented behavior from acceptance criteria verified by tests.

### Completed

| Requirement | Verified progress |
| --- | --- |
| Architecture and existing aggregates (§§3–4) | The four layers and configuration are present. Patient, UserAccount, Staff, and Appointment are framework-independent domain models with repository interfaces. PostgreSQL adapters use separate JPA entities and mappers. AppointmentProposal is owned by Appointment as a value object. |
| Account provisioning (AUTH-01–03) | Source confirms internal provisioning for established patients and active, eligible staff, with email matching and duplicate-account checks. The roles are PATIENT, OFFICE_STAFF, and ADMIN. BCrypt hashes are used for login, inactive accounts are rejected, and there is no public registration endpoint. |
| JWT authentication and authorization (AUTH-04–06) | Login, bearer validation, exact expiry, current account and role checks, HTTP 401/403, and profile ownership are covered by the authentication suite. |
| Appointment persistence and draft data (APT-01–03, §3) | PostgreSQL stores the full aggregate using relational columns and collection tables. Tests verify incomplete drafts, null and empty collections, order and duplicates, precise timestamps, historical states, ownership on lookup, and concurrent update rejection on the same appointment. The entity mapping declares uniqueness for request references and appointment numbers. |
| Patient appointment request API (APT-01–06, §13) | A patient can create, list, read, edit, submit, and reopen their own requests over HTTP. The owner-only list includes incomplete drafts. |
| Staff appointment monitoring (SCH-03, TRI-03–04, §13) | Office staff and administrators can see counts, search and filter submitted appointments, review assessment details, and retry eligible pending triage. |
| Insurance verification and record viewing (REC-01–03) | Patient-owned insurance submissions, manual office staff verification, and read-only bill and lab report access use PostgreSQL. Synthetic dev fixtures supply example records. |
| In-portal reminders and alerts (NOT-01–03) | Administrator lead-time settings, scheduled reminders, appointment and insurance alerts, and the patient notification feed use PostgreSQL. |

### Partial

| Requirement | Implemented and remaining |
| --- | --- |
| Patient profile (PAT-01–03) | GET and PUT select the patient from the authenticated principal. The JWT suite verifies HTTP profile ownership using mocked repositories. PUT validates contact fields and preserves name and email. When address or emergency contact is omitted, the nested DTO has no required-object constraint and the controller can throw a server error. Staff-verified changes and profile persistence across restart remain unverified. |
| Scheduling and attendance (SCH-01–06, LIFE-01–03, V5–V8) | Availability, slot generation, proposal responses, atomic booking and modification, upcoming appointments, history, staff attendance, and concurrent overlap protection are implemented. The provisional 24-hour cutoff includes the exact deadline. Specialty checks remain pending. |

### Pending

- **Trained ML and clinical handoff (TRI-01–06).** The internal mock workflow and assessment persistence are verified. Approved clinical inputs and privacy checks for real inference, trained model integration, and the clinical escalation and handoff workflow remain pending.
- **Emergency safety override (T5 / TRI-07).** Specification updated. Serious symptoms must trigger immediate emergency guidance and clinical referral regardless of ML score, consent, or availability. The override blocks automated scheduling and requires an appointment-linked audit record. Clinical approval of warning criteria and implementation remain pending. [Specification §8](SPECIFICATION.md#tri-07--mandatory-emergency-safety-override-t5)
- **Records (REC).** Production ingestion of bills and lab reports remains pending.
- **Deployment (§§3, 13–14).** Deployment CORS settings, controlled schema migrations, and production privacy and clinical readiness checks are pending.

### Inconsistencies with the requirements

- **Schema auto-update is still enabled by default.** The demo-data runner requires active `dev`. Hibernate schema auto-update remains in base configuration. [application.properties](src/main/resources/application.properties)
- **PAT-02.** A missing nested contact object can fail in the controller instead of being rejected as invalid input. [PatientProfileUpdateRequest.java](src/main/java/com/patientportal/presentation/dto/request/PatientProfileUpdateRequest.java)
- **Documentation naming.** The legacy workflow in AGENTS.md references PROJECT_SPECIFICATION.md, while its spec-driven workflow and the actual file use SPECIFICATION.md. [AGENTS.md](AGENTS.md)

### Review verification

Ran `mvn test` against a disposable local PostgreSQL 18.6 cluster using synthetic data. All five tests passed with zero skips. The suite covers appointment persistence and selected ownership and concurrency behavior. It does not establish end-to-end API, scheduling, clinical, or production readiness. This review changed only PROGRESS.md.

## Appointment PostgreSQL persistence

Implemented and verified on 2026-12-04.

- Switched the application's appointment storage to PostgreSQL behind the existing `AppointmentRepository` interface. Kept the in-memory implementation available for isolated tests.
- Added a separate `AppointmentJpaEntity`, Spring Data JPA repository, mapper, and PostgreSQL adapter. The adapter supports lookups by appointment ID, request reference, appointment number, and patient ID, as well as listing all appointments.
- Mapped appointment value objects with `@Embeddable` and collections with `@ElementCollection`. The relational mapping preserves incomplete drafts, null and empty collections, list order and duplicates, and nanosecond timestamp precision.
- Added the framework-independent `AppointmentState` record and `Appointment.restore` factory. They restore persisted state without replaying lifecycle transitions. Patient, reservation, and replacement appointment references remain identifiers.
- Wrapped appointment write use cases in transactions and added JPA optimistic locking to detect concurrent updates to the same appointment.

## Verification

Ran `mvn test` against a disposable PostgreSQL 18.6 instance using synthetic data. All five integration tests passed. They cover incomplete drafts and collections, invalid requests and reopening, proposals and terminal states, repository lookups and patient ownership, and a conflicting concurrent update.

The integration tests use a fresh schema in the PostgreSQL database specified by `APPOINTMENT_TEST_JDBC_URL`. Optional credentials can be supplied through `APPOINTMENT_TEST_DB_USER` and `APPOINTMENT_TEST_DB_PASSWORD`.

## Appointment persistence package layout

Moved the PostgreSQL appointment classes into `adapter`, `entity`, `mapper`, and `repository` packages to match patient persistence. Updated the imports and integration test wiring. All five PostgreSQL integration tests passed after the move.

## Migration scope

The appointment tables use the project's existing Hibernate schema configuration. The previous repository stored appointments only in the running application's memory, so the migration includes no historical data backfill. The appointment submission workflow, REST API, triage, and resource booking were outside the persistence migration.
