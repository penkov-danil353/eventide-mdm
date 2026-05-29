import logging

from fastapi import APIRouter, Depends

from database import Database
from helpers import check_web_token, allow_admins
from models.group import GroupModel
from models.user import UserModel

router = APIRouter(
    dependencies=[Depends(check_web_token)]
)
logger = logging.getLogger(__name__)


@router.get('/groups')
async def get_all_groups(user: UserModel = Depends(allow_admins)):
    db = Database()
    data = await db.get_all_groups()
    result = [group.model_dump(by_alias=False, exclude_none=False, mode='json') for group in data]
    return result


@router.post('/groups')
async def create_group(req: GroupModel, user: UserModel = Depends(allow_admins)):
    db = Database()
    group_id = await db.create_group(req)
    return {
        'status': 'ok',
        'group_id': group_id
    }


@router.get('/groups/{group_id}')
async def get_all_groups(group_id: str, user: UserModel = Depends(allow_admins)):
    db = Database()
    data = await db.get_group(group_id=group_id)
    result = data.model_dump(by_alias=False, exclude_none=False, mode='json')
    result['assignments'] = await db.get_all_devices(group_id=group_id)
    return result

