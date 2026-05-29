from typing import Optional, Any, Dict
from pydantic import BaseModel

from models.command import CommandType


class WebLoginRequest(BaseModel):
    username: str
    password: str


class CreateCommandRequest(BaseModel):
    type: CommandType
    payload: Optional[Dict[str, Any]] = None


class AssignDeviceToGroupRequest(BaseModel):
    group_id: str | None = None
