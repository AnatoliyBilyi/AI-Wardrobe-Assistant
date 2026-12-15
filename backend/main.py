from typing import Annotated

from fastapi import FastAPI, Query
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.requests import Request

from . import services
from .schemas import ApiError, Location, Recommendation, RecommendationRequest, Weather


app = FastAPI(title="AI Wardrobe Assistant", version="1.1.0")
ERRORS = {
    422: {"model": ApiError, "description": "Invalid input"},
    502: {"model": ApiError, "description": "Invalid upstream response"},
    503: {"model": ApiError, "description": "Upstream service unavailable"},
}


@app.exception_handler(RequestValidationError)
async def invalid_input(_request: Request, _error: RequestValidationError) -> JSONResponse:
    return JSONResponse(status_code=422, content={"code": "invalid_input"})


@app.exception_handler(services.ServiceError)
async def upstream_failure(_request: Request, error: services.ServiceError) -> JSONResponse:
    return JSONResponse(status_code=error.status, content={"code": error.code})


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.get("/locations", responses=ERRORS)
def locations(query: Annotated[str, Query(min_length=2, max_length=80)]) -> list[Location]:
    query = query.strip()
    if len(query) < 2:
        raise services.ServiceError(422, "invalid_input")
    return services.find_locations(query)


@app.get("/weather", responses=ERRORS)
def weather(
    name: Annotated[str, Query(min_length=1, max_length=80)],
    latitude: Annotated[float, Query(ge=-90, le=90)],
    longitude: Annotated[float, Query(ge=-180, le=180)],
) -> Weather:
    if not name.strip():
        raise services.ServiceError(422, "invalid_input")
    return services.get_weather(Location(name=name, latitude=latitude, longitude=longitude))


@app.post("/recommendations", responses=ERRORS)
def recommendations(data: RecommendationRequest) -> Recommendation:
    current = services.get_weather(data.location)
    outfit = services.get_outfit(data, current)
    return Recommendation(**outfit.model_dump(), weather=current)
