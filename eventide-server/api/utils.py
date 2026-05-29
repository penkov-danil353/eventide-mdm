from datetime import datetime
from typing import Tuple, Optional
import asyncio
import hashlib
import json

from bson import ObjectId

import database
from models.device import DeviceModel
from models.policy import ResolvedPolicyConfig, PolicyAssignmentTargetType


def calculate_policy_hash(config: ResolvedPolicyConfig) -> str:
    cfg = config.model_dump(exclude_none=True)
    det_json_str = json.dumps(cfg, separators=(',', ':'), sort_keys=True)
    return hashlib.sha256(det_json_str.encode('utf-8')).hexdigest()


async def resolve_device_policies(
        db,
        device: DeviceModel | str
) -> tuple[ResolvedPolicyConfig, str]:
    if isinstance(device, str):
        device = await db.get_device(device)

    policies = await db.get_device_policies(device_id=device.id, group_id=device.group_id)
    if not policies:
        empty_config = ResolvedPolicyConfig()
        return empty_config, calculate_policy_hash(empty_config)

    device_policies = {}
    for policy in policies:
        is_device_level = any(
            assignment.target_type == PolicyAssignmentTargetType.DEVICE
            and assignment.target_id == str(device.id)
            for assignment in policy.assignments
        )
        sort_key = (
            is_device_level,               # 1. приоритет уровня назначения (device > group)
            policy.priority,               # 2. значение поля priority
            policy.created_at.timestamp()  # 3. дата создания (timestamp)
        )
        current_policy = device_policies.get(policy.type)
        if not current_policy or sort_key > current_policy['sort_key']:
            device_policies[policy.type] = {
                'payload': policy.payload,
                'sort_key': sort_key
            }

    config_kwargs = {
        p_type: data['payload']
        for p_type, data in device_policies.items()
    }

    resolved_config = ResolvedPolicyConfig(**config_kwargs)
    return resolved_config, calculate_policy_hash(resolved_config)


async def enrollment_token_redeem(token_str: str) -> bool:
    if not token_str:
        return False

    db = database.Database()
    token = await db.get_enroll_token(token_str)
    if not token or token.is_used or token.expires_at <= datetime.now():
        return False

    token.is_used = True
    await db.edit_enroll_token(token=token)

    return True


async def enrollment_token_set_device_id(token_str: str, device_id: str) -> None:
    db = database.Database()
    token = await db.get_enroll_token(token_str)
    token.device_id = ObjectId(device_id)
    await db.edit_enroll_token(token=token)
    return
