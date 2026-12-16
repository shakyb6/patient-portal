import unittest
from pathlib import Path
from unittest.mock import patch

from fastapi.testclient import TestClient

from api import app as service
from model.random_forest_text_age import inference


MINIMAL = {"reasonForVisit": "cough", "age": 35, "takingMedication": False}


class PredictTests(unittest.TestCase):
    def test_real_bundle_and_startup_reuse(self):
        with patch.object(service, "load_demo_bundle", wraps=inference.load_demo_bundle) as load:
            with TestClient(service.app) as client:
                load.assert_called_once()
                band, = inference.predict_bands(service.app.state.bundle, [MINIMAL])
                for _ in range(2):
                    response = client.post("/predict", json=MINIMAL)
                    self.assertEqual(response.status_code, 200)
                    self.assertEqual(response.json(), {"urgencyScore": service.SCORES[band]})
                    self.assertIs(type(response.json()["urgencyScore"]), int)
            load.assert_called_once()

    def test_all_score_mappings(self):
        expected = {"ROUTINE": 15, "SOON": 45, "URGENT": 70, "EMERGENCY": 90}
        with patch.object(service, "load_demo_bundle"), TestClient(service.app) as client:
            for band, score in expected.items():
                with self.subTest(band=band), patch.object(service, "predict_bands", return_value=[band]):
                    response = client.post("/predict", json=MINIMAL)
                    self.assertEqual(response.status_code, 200)
                    self.assertEqual(response.json(), {"urgencyScore": score})

    def test_portal_optional_fields_and_valid_medication(self):
        cases = [
            {},
            {"visitType": None, "symptoms": None, "symptomDuration": None, "pregnant": None,
             "chronicConditions": None, "currentMedications": None, "allergies": None},
            {"visitType": "CONSULTATION", "chronicConditions": [], "currentMedications": [], "allergies": []},
            {"visitType": "FOLLOW_UP", "symptoms": "dry cough", "symptomDuration": "two days",
             "pregnant": False, "takingMedication": True, "currentMedications": ["vitamin D"]},
        ]
        with patch.object(service, "load_demo_bundle"), TestClient(service.app) as client:
            with patch.object(service, "predict_bands", return_value=["SOON"]) as predict:
                for fields in cases:
                    with self.subTest(fields=fields):
                        response = client.post("/predict", json=MINIMAL | fields)
                        self.assertEqual(response.status_code, 200)
                        sent, = predict.call_args.args[1]
                        for name, value in fields.items():
                            self.assertEqual(sent[name], value)

    def test_invalid_inputs_return_sanitized_422_without_inference(self):
        cases = [
            {},
            [],
            MINIMAL | {"reasonForVisit": " "},
            MINIMAL | {"age": True},
            MINIMAL | {"age": "35"},
            MINIMAL | {"age": -1},
            MINIMAL | {"age": 2_147_483_648},
            MINIMAL | {"takingMedication": "false"},
            MINIMAL | {"takingMedication": True},
            MINIMAL | {"takingMedication": True, "currentMedications": None},
            MINIMAL | {"takingMedication": True, "currentMedications": []},
            MINIMAL | {"takingMedication": True, "currentMedications": [" "]},
            MINIMAL | {"currentMedications": ["private medication text"]},
            MINIMAL | {"symptoms": 123},
            MINIMAL | {"allergies": [None]},
            MINIMAL | {"visitType": "LAB"},
            MINIMAL | {"patientId": "private identifier"},
        ]
        with patch.object(service, "load_demo_bundle"), TestClient(service.app) as client:
            with patch.object(service, "predict_bands") as predict:
                for payload in cases:
                    with self.subTest(payload=payload):
                        response = client.post("/predict", json=payload)
                        self.assert_invalid(response)
                for malformed in (b'{"reasonForVisit":"private text"', b'{"reasonForVisit":"\xff"}'):
                    response = client.post("/predict", content=malformed,
                                           headers={"Content-Type": "application/json"})
                    self.assert_invalid(response)
                predict.assert_not_called()

    def test_inference_exception_and_invalid_output_return_sanitized_503(self):
        with patch.object(service, "load_demo_bundle"), TestClient(service.app) as client:
            with patch.object(service, "predict_bands") as predict:
                predict.side_effect = [ValueError("private input"), ["unexpected band"], [], ["SOON", "URGENT"]]
                with self.assertLogs(service.logger, level="ERROR") as logs:
                    for _ in range(4):
                        response = client.post("/predict", json=MINIMAL)
                        self.assertEqual(response.status_code, 503)
                        self.assertEqual(response.json(), {"detail": "Prediction unavailable"})
                self.assertEqual(len(logs.records), 4)
                self.assertTrue(all(record.getMessage() == "Synthetic triage inference failed"
                                    for record in logs.records))

    def test_missing_bundle_prevents_startup(self):
        path = Path(__file__).with_name("missing-demo-bundle.joblib")
        with patch.object(inference, "BUNDLE_PATH", path):
            with self.assertRaises(FileNotFoundError), TestClient(service.app):
                self.fail("The app started without its model bundle")

    def assert_invalid(self, response):
        self.assertEqual(response.status_code, 422)
        self.assertEqual(response.json(), {"detail": "Invalid prediction input"})
