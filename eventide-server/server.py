import logging

import uvicorn
from starlette.staticfiles import StaticFiles
from fastapi import FastAPI, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse, FileResponse

from api.public import router as public_api_router
from api.private import router as protected_api_router
from admin.public import router as public_admin_router
from admin.private import router as protected_admin_router

app = FastAPI()
app.include_router(public_api_router)
app.include_router(protected_api_router)
app.include_router(public_admin_router)
app.include_router(protected_admin_router)
app.mount('/panel', StaticFiles(directory='admin/static', html=True), name='panel')


logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)


@app.exception_handler(RequestValidationError)
async def validation_exception_handler(request: Request, exc: RequestValidationError):
    raw_body = await request.body()
    logger.error(
        f'validation error 422, path: {request.method} {request.url.path}\n'
        f'req body: {raw_body.decode("utf-8", errors="replace")}\n'
        f'pydantic errors: {exc.errors()}'
    )

    return JSONResponse(
        status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
        content={'detail': exc.errors(), 'body': exc.body},
    )


@app.get('/')
async def root():
    return {'message': 'Service is running'}


@app.get('/agent.apk')
async def agent():
    return FileResponse(path='agent/eventide.apk', filename='eventide.apk', media_type='application/zip')


if __name__ == '__main__':
    uvicorn.run(app, host='0.0.0.0', port=80)
