"""Local inference for the synthetic text-plus-age Random Forest demo."""

from pathlib import Path
import re

import joblib
import pandas as pd

BUNDLE_PATH = Path(__file__).with_name("bundle.joblib")
BANDS = ("ROUTINE", "SOON", "URGENT", "EMERGENCY")
LIST_FIELDS = ("chronicConditions", "currentMedications", "allergies")
LITERAL_BANDS = re.compile(r"\b(?:routine|soon|urgent|emergency)\b", re.IGNORECASE)


def normal_text(value):
    return " ".join(re.findall(r"\w+", LITERAL_BANDS.sub(" ", value).casefold()))


def prepare_input(payload):
    """Validate the notebook's portal-shaped input and build the fitted transformer's columns."""
    visit = payload.get("visitType")
    if visit is not None and visit not in ("CONSULTATION", "FOLLOW_UP"):
        raise ValueError("Visit type must be consultation or follow-up")
    reason = payload.get("reasonForVisit")
    if not isinstance(reason, str) or not reason.strip():
        raise ValueError("Reason is required")
    age = payload.get("age")
    if type(age) is not int or age < 0:
        raise ValueError("A nonnegative integer age is required")
    taking = payload.get("takingMedication")
    pregnant = payload.get("pregnant")
    if type(taking) is not bool or (pregnant is not None and type(pregnant) is not bool):
        raise ValueError("Invalid medication or pregnancy flag")
    for field in ("symptoms", "symptomDuration"):
        value = payload.get(field)
        if value is not None and not isinstance(value, str):
            raise ValueError(f"{field} must be text or null")

    prepared = {
        "intake": normal_text(reason + " " + (payload.get("symptoms") or "")),
        "age": age,
        "pregnant": "missing" if pregnant is None else str(pregnant).lower(),
        "takingMedication": str(taking).lower(),
    }
    for field in LIST_FIELDS:
        value = payload.get(field)
        if value is not None and (not isinstance(value, list)
                                  or any(not isinstance(item, str) or not item.strip() for item in value)):
            raise ValueError(f"{field} must be a list of nonblank strings or null")
        if field == "currentMedications" and taking != bool(value):
            raise ValueError("Medication status and current medication list must agree")
        prepared[field + "State"] = "missing" if value is None else ("reported" if value else "empty")
        prepared[field + "Count"] = len(value or [])
    return prepared


def load_demo_bundle():
    """Load the trusted artifact stored beside this module."""
    bundle = joblib.load(BUNDLE_PATH)
    transformer = bundle["preprocessor"]
    classifier = bundle["classifier"]
    indices = bundle["feature_indices"]
    text = transformer.output_indices_["text"]
    names = transformer.get_feature_names_out()
    if (bundle["demo_only"] is not True or bundle["bands"] != BANDS
            or tuple(classifier.classes_) != tuple(range(len(BANDS)))
            or tuple(indices[:-1]) != tuple(range(text.start, text.stop))
            or names[indices[-1]] != "numeric__age"
            or classifier.n_features_in_ != len(indices)):
        raise ValueError("Unexpected Random Forest bundle schema")
    return bundle


def predict_bands(bundle, payloads):
    """Return urgency bands for a batch of synthetic requests."""
    prepared = pd.DataFrame([prepare_input(payload) for payload in payloads])
    features = bundle["preprocessor"].transform(prepared)[:, bundle["feature_indices"]]
    return [bundle["bands"][label] for label in bundle["classifier"].predict(features)]
