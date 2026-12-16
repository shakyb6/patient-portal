"""Local urgency scoring for synthetic demo inputs."""

from contextlib import asynccontextmanager
import logging
from typing import Literal

from fastapi import FastAPI, Request
from fastapi.exception_handlers import http_exception_handler
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field, model_validator
from starlette.exceptions import HTTPException

from model.random_forest_text_age.inference import load_demo_bundle, predict_bands, prepare_input


SCORES = {"ROUTINE": 15, "SOON": 45, "URGENT": 70, "EMERGENCY": 90}
logger = logging.getLogger(__name__)


class PredictionInput(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)

    reasonForVisit: str
    age: int = Field(ge=0, le=2_147_483_647)
    takingMedication: bool
    visitType: Literal["CONSULTATION", "FOLLOW_UP"] | None = None
    symptoms: str | None = None
    symptomDuration: str | None = None
    pregnant: bool | None = None
    chronicConditions: list[str] | None = None
    currentMedications: list[str] | None = None
    allergies: list[str] | None = None

    @model_validator(mode="after")
    def validate_portal_input(self):
        prepare_input(self.model_dump())
        return self


class PredictionOutput(BaseModel):
    urgencyScore: int


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.bundle = load_demo_bundle()
    yield


app = FastAPI(title="Synthetic triage demo", lifespan=lifespan)


@app.exception_handler(RequestValidationError)
async def invalid_request(_request: Request, _error: RequestValidationError):
    return JSONResponse(status_code=422, content={"detail": "Invalid prediction input"})


@app.exception_handler(HTTPException)
async def handle_http_error(request: Request, error: HTTPException):
    if error.status_code == 400 and request.url.path == "/predict":
        # FastAPI reports body decoding errors such as invalid UTF-8 as HTTP 400.
        return JSONResponse(status_code=422, content={"detail": "Invalid prediction input"})
    return await http_exception_handler(request, error)


@app.post("/predict", response_model=PredictionOutput)
def predict(payload: PredictionInput, request: Request):
    try:
        (band,) = predict_bands(request.app.state.bundle, [payload.model_dump()])
        return PredictionOutput(urgencyScore=SCORES[band])
    except Exception:
        logger.error("Synthetic triage inference failed")
        raise HTTPException(status_code=503, detail="Prediction unavailable") from None
