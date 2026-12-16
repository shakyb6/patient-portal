# Random Forest text-plus-age bundle

Use this bundle only for local demos with synthetic inputs. Keep it out of clinical triage, scheduling and real patient workflows.

`bundle.joblib` stores the fitted Random Forest, preprocessing, selected feature indices, urgency class mapping and training provenance. The classifier uses TF-IDF features from the combined reason and symptoms plus scaled age. The helper accepts the Spring Boot intake field names and checks the medication flag against the medication list. Symptoms and other optional context accept null or omitted values. Optional context fields other than symptoms are outside the selected feature set.

From this directory, use Python 3.12 and install the versions used for export and reload verification.

```powershell
python -m pip install numpy==2.5.5 pandas==3.1.2 scipy==1.18.1 scikit-learn==1.8.0 joblib==1.6.0
```

In Python, load the bundle once and pass a list of synthetic inputs.

```python
from inference import load_demo_bundle, predict_bands

bundle = load_demo_bundle()
print(predict_bands(bundle, [{
    "visitType": "CONSULTATION",
    "reasonForVisit": "cough",
    "age": 35,
    "takingMedication": False,
}]))
# ['SOON']
```

Use only the trusted local artifact. Joblib deserialization can execute code.

## Verification and limitations

The selected 100-tree fit used seed 42 and 2,403 rows from 36 training scenario groups. It reproduced the recorded confusion matrix on 798 rows from 12 validation groups and the predictions for eight short synthetic probes. All 806 predictions matched after reload in a fresh Python process. [Executed comparison notebook](../../notebooks/triage_random_forest_feature_comparison.ipynb)

Validation macro F1 was 0.5445. The model flagged 7 of 599 non-emergency cases as EMERGENCY and identified 0 of 199 emergencies. It classified 67 emergencies as SOON and 132 as URGENT. Evaluation used synthetic examples and provides no clinical validation.

Bundle SHA-256

```text
713fd9646e8f55b4eec9225051cde21dc11f4dfee3dba2f3968ce3efbbd5b3b5
```
