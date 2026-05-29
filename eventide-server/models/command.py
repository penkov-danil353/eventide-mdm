from datetime import datetime
from enum import Enum
from typing import Optional, Any, Dict

from pydantic import BaseModel, Field, ConfigDict

from models.objectid import PyObjectId


class CommandStatus(str, Enum):
    PENDING = 'pending'
    SENT = 'sent'
    COMPLETED = 'completed'
    FAILED = 'failed'
    CANCELED = 'canceled'


class CommandType(str, Enum):
    LOCK_DEVICE = 'lock_device'
    WIPE_DEVICE = 'wipe_device'
    SEND_NOTIFICATION = 'send_notification'
    REBOOT_DEVICE = 'reboot_device'


class CommandModel(BaseModel):
    model_config = ConfigDict(use_enum_values=True)

    id: Optional[PyObjectId] = Field(alias='_id', default=None)
    device: PyObjectId

    status: CommandStatus = CommandStatus.PENDING
    type: CommandType
    payload: Optional[Dict[str, Any]] = None

    result_data: Optional[Dict[str, Any]] = None
    error_message: Optional[str] = None

    created_at: datetime
    updated_at: Optional[datetime] = None

