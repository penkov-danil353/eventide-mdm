import logging
from datetime import datetime
from typing import List, Optional

from motor.motor_asyncio import AsyncIOMotorClient
from bson.objectid import ObjectId

import config
from models.command import CommandModel, CommandStatus
from models.device import DeviceModel
from models.enroll_token import EnrollmentTokenModel
from models.group import GroupModel
from models.policy import PolicyAssignmentTargetType, policy_list_adapter, PolicyRecord, PolicyAssignment
from models.user import UserModel


class Database:
    _instance = None

    def __new__(cls):
        if cls._instance is None:
            cls._instance = super().__new__(cls)
            cls._instance._initialized = False
        return cls._instance

    def __init__(self):
        if not self._initialized:
            self.client = AsyncIOMotorClient(config.MONGO_STRING)
            self.db = self.client.eventide
            self._initialized = True

    async def create_device(self, device: DeviceModel) -> str:
        dmp = device.model_dump(by_alias=True, exclude_none=True)
        result = await self.db.devices.insert_one(dmp)
        return result.inserted_id

    async def get_device(self, device_id: str | ObjectId) -> Optional[DeviceModel]:
        if type(device_id) is str:
            device_id = ObjectId(device_id)
        info = await self.db.devices.find_one({'_id': ObjectId(device_id)})
        if not info:
            return None
        return DeviceModel(**info)

    async def get_all_devices(self, group_id: Optional[str | ObjectId] = None) -> List[DeviceModel]:
        query = {}
        if group_id:
            query['group_id'] = ObjectId(group_id)
        raw_docs = await self.db.devices.find(query).to_list(length=None)
        result = [DeviceModel(**device) for device in raw_docs]
        return result

    async def update_device(self, device: DeviceModel, update_last_seen: bool):
        try:
            if update_last_seen:
                device.last_seen = datetime.now()
            dmp = device.model_dump(exclude_unset=True, by_alias=True, exclude_none=True)
            dmp.pop('_id')
            result = await self.db.devices.update_one(
                {'_id': device.id},
                {'$set': dmp}
            )
            if result.modified_count == 0:
                logging.debug(f'device {device.id} was not updated')
                return False
            return True

        except Exception as e:
            logging.error(f'Error updating device {device.id}: {e.with_traceback(None)}')
            return False


    async def create_group(self, group: GroupModel) -> str:
        dmp = group.model_dump(by_alias=True, exclude_none=True)
        result = await self.db.groups.insert_one(dmp)
        return result.inserted_id

    async def get_all_groups(self) -> List[GroupModel]:
        raw_docs = await self.db.groups.find().to_list(length=None)
        result = [GroupModel(**group) for group in raw_docs]
        return result

    async def get_group(self, group_id: str | ObjectId) -> Optional[GroupModel]:
        if type(group_id) is str:
            group_id = ObjectId(group_id)
        info = await self.db.groups.find_one({'_id': group_id})
        if not info:
            return None
        return GroupModel(**info)

    async def create_command(self, command: CommandModel) -> str:
        dmp = command.model_dump(by_alias=True, exclude_none=True)
        result = await self.db.commands.insert_one(dmp)
        return result.inserted_id

    async def get_command(self, command_id: str | ObjectId) -> CommandModel:
        if type(command_id) is str:
            command_id = ObjectId(command_id)
        info = await self.db.commands.find_one({'_id': command_id})
        if not info:
            raise Exception('command not found')
        return CommandModel(**info)

    async def get_commands(self, device_id: str | ObjectId, status: Optional[CommandStatus] = None) -> list[CommandModel]:
        if type(device_id) is str:
            device_id = ObjectId(device_id)

        query = {'device': device_id}
        if status:
            query['status'] = status

        raw_docs = await self.db.commands.find(query).sort({'created_at': -1}).to_list(length=None)
        result = [CommandModel(**command) for command in raw_docs]
        return result

    async def update_command(self, command: CommandModel) -> bool:
        try:
            command.updated_at = datetime.now()
            dmp = command.model_dump(exclude_unset=True, by_alias=True, exclude_none=True)
            dmp.pop('_id')
            result = await self.db.commands.update_one(
                {'_id': command.id},
                {'$set': dmp}
            )
            if result.modified_count == 0:
                logging.debug(f'command {command.id} was not updated')
                return False
            return True

        except Exception as e:
            logging.error(f'Error updating command {command.id}: {e.with_traceback(None)}')
            return False


    async def create_policy(self, policy: PolicyRecord) -> str:
        dmp = policy.model_dump(by_alias=True, exclude_none=True)
        result = await self.db.policies.insert_one(dmp)
        return str(result.inserted_id)

    async def get_policy(self, policy_id: str | ObjectId) -> Optional[PolicyRecord]:
        if type(policy_id) is str:
            policy_id = ObjectId(policy_id)
        info = await self.db.policies.find_one({'_id': policy_id})
        if not info:
            return None
        return policy_list_adapter.validate_python([info])[0]

    async def get_all_policies(self) -> List[PolicyRecord]:
        info = await self.db.policies.find().to_list(length=None)
        policies = policy_list_adapter.validate_python(info)
        return policies

    async def edit_policy(self, policy: PolicyRecord) -> bool:
        dmp = policy.model_dump(exclude_unset=True, by_alias=True, exclude_none=True)
        dmp.pop('_id')
        result = await self.db.policies.update_one(
            {'_id': policy.id},
            {'$set': dmp}
        )
        return result.modified_count > 0

    async def delete_policy(self, policy_id: str | ObjectId) -> bool:
        result = await self.db.policies.delete_one({'_id': ObjectId(policy_id)})
        return result.deleted_count > 0

    async def add_policy_assignment(self, policy_id: str | ObjectId, assignment: PolicyAssignment) -> bool:
        assignment_dict = assignment.model_dump()
        result = await self.db.policies.update_one(
            {'_id': ObjectId(policy_id)},
            {'$addToSet': {'assignments': assignment_dict}}
        )
        return result.modified_count > 0

    async def remove_policy_assignment(self, policy_id: str | ObjectId, target_id: str) -> bool:
        result = await self.db.policies.update_one(
            {'_id': ObjectId(policy_id)},
            {'$pull': {'assignments': {'target_id': str(target_id)}}}
        )
        return result.modified_count > 0

    async def get_device_policies(self, device_id: str | ObjectId, group_id: Optional[str | ObjectId] = None) -> List[PolicyRecord]:
        cond = [
            {'target_type': PolicyAssignmentTargetType.DEVICE, 'target_id': str(device_id)}
        ]
        if group_id:
            cond.append(
                {'target_type': PolicyAssignmentTargetType.GROUP, 'target_id': str(group_id)}
            )
        query = {
            'assignments': {
                '$elemMatch': {
                    '$or': cond
                }
            }
        }
        raw_policies = await self.db.policies.find(query).to_list(length=None)
        policies = policy_list_adapter.validate_python(raw_policies)
        return policies

    async def get_enroll_token(self, token: str) -> Optional[EnrollmentTokenModel]:
        info = await self.db.enroll_tokens.find_one({'token': token})
        if not info:
            return None
        return EnrollmentTokenModel(**info)

    async def create_enroll_token(self, token: EnrollmentTokenModel) -> str:
        dmp = token.model_dump(by_alias=True, exclude_none=True)
        result = await self.db.enroll_tokens.insert_one(dmp)
        return str(result.inserted_id)

    async def edit_enroll_token(self, token: EnrollmentTokenModel) -> bool:
        dmp = token.model_dump(exclude_unset=True, by_alias=True, exclude_none=True)
        dmp.pop('_id')
        result = await self.db.enroll_tokens.update_one(
            {'_id': token.id},
            {'$set': dmp}
        )
        return result.modified_count > 0

    async def get_user(self, username: str | None, user_id: str | ObjectId | None = None) -> Optional[UserModel]:
        query = {}
        if username:
            query['username'] = username
        elif user_id:
            query['_id'] = user_id

        info = await self.db.users.find_one(query)
        if not info:
            return None
        return UserModel(**info)

    async def create_user(self, user: UserModel) -> str:
        dmp = user.model_dump(by_alias=True, exclude_none=True)
        result = await self.db.users.insert_one(dmp)
        return str(result.inserted_id)
