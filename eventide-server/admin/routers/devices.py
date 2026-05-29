import datetime

from fastapi import APIRouter, Depends, HTTPException

import api.utils
from database import Database
from helpers import check_web_token, allow_all_users, allow_admins
from models.command import CommandType, CommandModel
from models.objectid import PyObjectId
from models.user import UserModel
from models.web import CreateCommandRequest, AssignDeviceToGroupRequest
from api.utils import resolve_device_policies

router = APIRouter(
    dependencies=[Depends(check_web_token)]
)


@router.get('/devices')
async def get_devices(user: UserModel = Depends(allow_all_users)):
    db = Database()
    devices = await db.get_all_devices()
    result = [device.model_dump(by_alias=False, exclude_none=False, mode='json') for device in devices]
    return result


@router.get('/device/{device_id}')
async def get_device(device_id: str, user: UserModel = Depends(allow_all_users)):
    db = Database()
    device = await db.get_device(device_id)
    if device is None:
        return None
    dmp = device.model_dump(by_alias=False, exclude_none=False, mode='json')
    return dmp


@router.get('/device_commands/{device_id}/types')
async def get_device_command_types(device_id: str, user: UserModel = Depends(allow_all_users)):
    return [t.value for t in CommandType]


@router.get('/device_commands/{device_id}')
async def get_device_commands(device_id: str, user: UserModel = Depends(allow_all_users)):
    db = Database()
    commands = await db.get_commands(device_id=device_id)
    return commands


@router.post('/device_commands/{device_id}/create')
async def create_device_command(device_id: str, req: CreateCommandRequest, user: UserModel = Depends(allow_admins)):
    db = Database()
    command = CommandModel(
        device=PyObjectId(device_id),
        type=req.type,
        payload=req.payload,
        created_at=datetime.datetime.now()
    )
    idx = await db.create_command(command)
    return {'status': 'ok', 'command_id': str(idx)}


@router.post('/device/{device_id}/group')
async def assign_device_to_group(device_id: str, req: AssignDeviceToGroupRequest, user: UserModel = Depends(allow_admins)):
    db = Database()
    device = await db.get_device(device_id)
    device.group_id = req.group_id
    await db.update_device(device, update_last_seen=False)
    return {
        'status': 'ok'
    }


@router.get('/device/{device_id}/resolved_policy')
async def get_device_resolved_policy(device_id: str, user: UserModel = Depends(allow_admins)):
    db = Database()
    device = await db.get_device(device_id)
    if not device:
        raise HTTPException(status_code=404, detail='device not found')

    resolved_config, policy_hash = await api.utils.resolve_device_policies(db, device)
    return {
        'config': resolved_config.model_dump(exclude_none=True),
        'hash': policy_hash
    }
