import os
import uuid
from datetime import datetime, timedelta

import database
from models.enroll_token import EnrollmentTokenModel


async def create_enrollment_token(duration_hours: int = 24) -> str:
    enrollment_token = str(uuid.UUID(bytes=os.urandom(16), version=4))
    model = EnrollmentTokenModel(
        token=enrollment_token,
        is_used=False,
        created_at=datetime.now(),
        expires_at=datetime.now() + timedelta(hours=duration_hours)
    )
    await database.Database().create_enroll_token(model)
    return enrollment_token
