import enum
from typing import Optional
from pydantic import BaseModel, Field

from models.objectid import PyObjectId


class Role(str, enum.Enum):
    SYSADMIN = 'sys_admin'
    ADMIN = 'admin'
    AUDITOR = 'auditor'


class UserModel(BaseModel):
    id: Optional[PyObjectId] = Field(alias='_id', default=None)
    role: Role = Role.ADMIN
    username: str
    password_hash: str
