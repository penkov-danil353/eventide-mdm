import logging

from fastapi import APIRouter, Depends

from database import Database
from helpers import check_web_token, allow_admins
from models.objectid import PyObjectId
from models.policy import PolicyRecord, PolicyAssignment
from models.user import UserModel

router = APIRouter(
    dependencies=[Depends(check_web_token)]
)
logger = logging.getLogger(__name__)


@router.get('/policies')
async def get_all_policies(user: UserModel = Depends(allow_admins)):
    db = Database()
    data = await db.get_all_policies()
    result = [policy.model_dump(by_alias=False, exclude_none=False, mode='json') for policy in data]
    return result


@router.post('/policies')
async def create_policy(req: PolicyRecord, user: UserModel = Depends(allow_admins)):
    db = Database()
    policy_id = await db.create_policy(req)
    return {
        'status': 'ok',
        'policy_id': policy_id
    }


@router.get('/policies/{policy_id}')
async def get_policy(policy_id: str, user: UserModel = Depends(allow_admins)):
    db = Database()
    policy = await db.get_policy(policy_id=policy_id)
    result = policy.model_dump(by_alias=False, exclude_none=False, mode='json')
    return result


@router.put('/policies/{policy_id}')
async def edit_policy(policy_id: str, req: PolicyRecord, user: UserModel = Depends(allow_admins)):
    db = Database()
    req.id = PyObjectId(policy_id)
    result = await db.edit_policy(req)
    return {
        'status': 'ok',
        'result': result
    }


@router.delete('/policies/{policy_id}')
async def delete_policy(policy_id: str, user: UserModel = Depends(allow_admins)):
    db = Database()
    result = await db.delete_policy(policy_id)
    return {
        'status': 'ok',
        'result': result
    }


@router.post('/policies/{policy_id}/assignments')
async def assign_policy(policy_id: str, req: PolicyAssignment, user: UserModel = Depends(allow_admins)):
    db = Database()
    result = await db.add_policy_assignment(policy_id, req)
    return {
        'status': 'ok',
        'result': result
    }


@router.delete('/policies/{policy_id}/assignments/{target_id}')
async def unassign_policy(policy_id: str, target_id: str, user: UserModel = Depends(allow_admins)):
    db = Database()
    result = await db.remove_policy_assignment(policy_id=policy_id, target_id=target_id)
    return {
        'status': 'ok',
        'result': result
    }
