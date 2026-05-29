import datetime

from fastapi import APIRouter, HTTPException

from api import utils
from database import Database
from helpers import create_device_token
from models.device import DeviceModel
from models.mobile_api import EnrollmentRequestModel

router = APIRouter(
    prefix='/api/v1'
)


@router.post('/enroll')
async def enroll_device(device_data: EnrollmentRequestModel):
    status = await utils.enrollment_token_redeem(device_data.enrollment_token)
    if not status:
        raise HTTPException(status_code=403, detail='invalid enrollment token')

    db = Database()
    device = DeviceModel(
        identifiers=device_data.identifiers,
        model=device_data.model,
        registered_at=datetime.datetime.now()
    )
    device_id = await db.create_device(device)
    await utils.enrollment_token_set_device_id(token_str=device_data.enrollment_token, device_id=device_id)

    access_token = create_device_token(device_id=str(device_id))
    return {'token': access_token}
