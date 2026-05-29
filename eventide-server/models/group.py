from datetime import datetime
from typing import Optional, List

from pydantic import BaseModel, Field, TypeAdapter

from models.objectid import PyObjectId


class GroupModel(BaseModel):
    id: Optional[PyObjectId] = Field(alias='_id', default=None)
    name: str
    description: Optional[str] = None
    created_at: datetime = datetime.now()


group_list_adapter = TypeAdapter(List[GroupModel])
