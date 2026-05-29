from datetime import datetime
from enum import Enum
from typing import Optional, Literal, List, Union

from pydantic import BaseModel, Field, TypeAdapter, ConfigDict

from models.objectid import PyObjectId


class PolicyAssignmentTargetType(str, Enum):
    DEVICE = 'device'
    GROUP = 'group'


class PolicyAssignment(BaseModel):
    model_config = ConfigDict(use_enum_values=True)

    target_type: PolicyAssignmentTargetType
    target_id: str


class PasswordPolicyPayload(BaseModel):
    minimum_length: Optional[int] = None
    max_failed_passwords_for_wipe: Optional[int] = None
    complexity: Optional[Literal['LOW', 'MEDIUM', 'HIGH']] = None


class RestrictionsPayload(BaseModel):
    camera_disabled: Optional[bool] = None
    screen_capture_disabled: Optional[bool] = None
    user_restrictions: Optional[List[str]] = None


class KioskModePayload(BaseModel):
    allowed_packages: List[str] = []
    auto_start_package: Optional[str] = None
    allow_global_actions: Optional[bool] = False


class ResolvedPolicyConfig(BaseModel):
    password_policy: Optional[PasswordPolicyPayload] = None
    restrictions: Optional[RestrictionsPayload] = None
    kiosk_mode: Optional[KioskModePayload] = None


class PolicyDocumentBase(BaseModel):
    id: Optional[PyObjectId] = Field(alias='_id', default=None)
    name: str
    priority: int = 0
    created_at: datetime = datetime.now()
    assignments: List[PolicyAssignment] = []


class RestrictionsPolicy(PolicyDocumentBase):
    type: Literal['restrictions']
    payload: RestrictionsPayload


class PasswordPolicy(PolicyDocumentBase):
    type: Literal['password_policy']
    payload: PasswordPolicyPayload


class KioskModePolicy(PolicyDocumentBase):
    type: Literal['kiosk_mode']
    payload: KioskModePayload


PolicyRecord = Union[RestrictionsPolicy, PasswordPolicy, KioskModePolicy]
policy_list_adapter = TypeAdapter(List[PolicyRecord])
