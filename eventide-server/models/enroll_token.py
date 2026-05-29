from datetime import datetime
from typing import Optional

from pydantic import BaseModel, Field

from models.objectid import PyObjectId


class EnrollmentTokenModel(BaseModel):
    id: Optional[PyObjectId] = Field(alias='_id', default=None)

    token: str
    is_used: bool = False
    device_id: Optional[PyObjectId] = None

    created_at: datetime = datetime.now()
    expires_at: datetime
