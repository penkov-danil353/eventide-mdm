from datetime import datetime
from enum import Enum
from typing import Optional, List

from pydantic import BaseModel, Field, ConfigDict

from models.objectid import PyObjectId


class DeviceStatus(str, Enum):
    ACTIVE = 'active'
    BLOCKED = 'blocked'
    UNENROLLED = 'unenrolled'


class DeviceIdentifiersModel(BaseModel):
    imei: Optional[str] = None
    serial_number: Optional[str] = None
    android_id: Optional[str] = None


class InstalledAppModel(BaseModel):
    package_name: str
    app_name: str
    version_name: str
    version_code: int
    is_system: bool


class DeviceTelemetryReportModel(BaseModel):
    os_version: str
    uptime_seconds: int

    battery_level: Optional[int] = None
    is_charging: Optional[bool] = None

    ram_free: Optional[int] = None
    ram_total: Optional[int] = None
    storage_free: Optional[int] = None
    storage_total: Optional[int] = None

    connection_type: Optional[str] = None
    local_ip: Optional[str] = None

    installed_apps: List[InstalledAppModel] = []
    last_updated: Optional[datetime] = None


class DeviceModel(BaseModel):
    model_config = ConfigDict(use_enum_values=True)
    id: Optional[PyObjectId] = Field(alias='_id', default=None)
    status: DeviceStatus = DeviceStatus.ACTIVE

    model: Optional[str] = None
    identifiers: DeviceIdentifiersModel
    metadata: Optional[DeviceTelemetryReportModel] = None

    group_id: Optional[PyObjectId] = None
    applied_policy_version: Optional[str] = None

    last_seen: Optional[datetime] = None
    registered_at: datetime
