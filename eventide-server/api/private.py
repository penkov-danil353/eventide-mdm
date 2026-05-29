import datetime
import logging

from fastapi import APIRouter, Depends

from database import Database
import api.utils
from helpers import check_device_token
from models.command import CommandStatus
from models.device import DeviceModel
from models.mobile_api import DeviceSyncRequestModel

router = APIRouter(
    prefix='/api/v1',
    dependencies=[Depends(check_device_token)]
)

logger = logging.getLogger(__name__)


@router.post('/sync')
async def sync_device(payload: DeviceSyncRequestModel, device: DeviceModel = Depends(check_device_token)):
    db = Database()
    logger.debug(f'sync_device start device_id: {device.id}')

    for result in payload.reports:
        logger.warning(f'processing result for command: {result.command_id}')
        try:
            command = await db.get_command(command_id=result.command_id)
            if command:
                command.status = result.status
                command.error_message = result.error_message
                command.result_data = result.result_data
                await db.update_command(command)
        except Exception as e:
            logger.error(f'failed to update command {result.command_id}: {e}')

    payload.telemetry.last_updated = datetime.datetime.now()
    device.metadata = payload.telemetry
    current_hash = payload.policy_hash
    device.applied_policy_version = current_hash
    await db.update_device(device, update_last_seen=True)

    pending_commands = await db.get_commands(device_id=device.id, status=CommandStatus.PENDING)
    commands_response = []
    for command in pending_commands:
        dmp = command.model_dump(
            by_alias=False,
            mode='json',
            exclude_none=True,
            exclude={'device', 'created_at'}
        )
        dmp['command_id'] = dmp.pop('id', None)
        commands_response.append(dmp)

    expected_policy, expected_hash = await api.utils.resolve_device_policies(db, device)
    policy_response = None
    if expected_hash.lower() != current_hash.lower():
        policy_response = expected_policy.model_dump(by_alias=False, mode='json', exclude_none=True)

    return {
        'status': 'ok',
        'commands': None if not commands_response else commands_response,
        'policy': policy_response
    }
