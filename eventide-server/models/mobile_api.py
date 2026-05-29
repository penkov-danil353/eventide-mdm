from datetime import datetime
from typing import Optional, Literal, Any, Dict, List

from bson import ObjectId
from pydantic import BaseModel, Field, ConfigDict

from models.command import CommandStatus, CommandModel
from models.device import DeviceIdentifiersModel, DeviceTelemetryReportModel
from models.objectid import PyObjectId


class EnrollmentRequestModel(BaseModel):
    enrollment_token: str
    identifiers: DeviceIdentifiersModel
    model: str


class CommandResultModel(BaseModel):
    model_config = ConfigDict(use_enum_values=True)

    command_id: PyObjectId = Field(default_factory=ObjectId)
    status: Literal[CommandStatus.COMPLETED, CommandStatus.FAILED]
    error_message: Optional[str] = None
    result_data: Optional[Dict[str, Any]] = None
    executed_at: datetime


class DeviceReportModel(BaseModel):
    results: List[CommandResultModel]


class PolicyErrorModel(BaseModel):
    category: str
    error: str


class DeviceSyncRequestModel(BaseModel):
    reports: List[CommandResultModel]
    policy_errors: List[PolicyErrorModel] = []
    telemetry: DeviceTelemetryReportModel
    policy_hash: str


class DeviceSyncResponseModel(BaseModel):
    commands: List[CommandModel]
    policy: Optional[Dict[str, Any]] = None
