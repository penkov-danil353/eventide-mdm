import base64
import io
import json
import logging
import hashlib

from fastapi import APIRouter, Depends, Response
import qrcode
from qrcode.image.pure import PyPNGImage

import config
from admin import utils
from helpers import check_web_token, allow_admins
from models.user import UserModel
from admin.routers.devices import router as devices_router
from admin.routers.policies import router as policies_router
from admin.routers.groups import router as groups_router

router = APIRouter(
    prefix='/panel/web_api/v1',
    dependencies=[Depends(check_web_token)]
)
router.include_router(devices_router)
router.include_router(policies_router)
router.include_router(groups_router)

logger = logging.getLogger(__name__)


@router.get('/qrcode')
async def get_qrcode(user: UserModel = Depends(allow_admins)):
    file = open('agent/eventide.apk', 'rb').read()
    checksum = base64.urlsafe_b64encode(hashlib.sha256(file).digest()).decode('utf-8').replace('=', '')

    token = await utils.create_enrollment_token(duration_hours=24)
    admin_extras = {
        'server_url': config.DOMAIN,
        'enrollment_token': token
    }

    payload = {
        'android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME': 'ru.eventide/.MdmDeviceAdminReceiver',
        'android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION': f'{config.DOMAIN}/agent.apk',
        'android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_CHECKSUM': checksum,
        'android.app.extra.PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED': True,
        'android.app.extra.PROVISIONING_SKIP_ENCRYPTION': True,
        'android.app.extra.PROVISIONING_ADMIN_EXTRAS_BUNDLE': admin_extras
    }
    buffer = io.BytesIO()
    qrcode.make(json.dumps(payload), image_factory=PyPNGImage).save(buffer)
    return Response(content=buffer.getvalue(), media_type='image/png')


