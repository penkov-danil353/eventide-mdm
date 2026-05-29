from typing import List

from fastapi import Depends, HTTPException, status, Cookie
from fastapi.security import OAuth2PasswordBearer
from jose import JWTError, jwt
from database import Database
from models.device import DeviceModel, DeviceStatus
from models.user import Role, UserModel
from config import DEVICE_SECRET_KEY, WEB_SECRET_KEY


oauth2_scheme = OAuth2PasswordBearer(tokenUrl='/api/v1/auth/device')


def create_device_token(device_id: str) -> str:
    to_encode = {'sub': device_id}
    encoded_jwt = jwt.encode(to_encode, DEVICE_SECRET_KEY, algorithm='HS256')
    return encoded_jwt


async def check_device_token(token: str = Depends(oauth2_scheme)) -> DeviceModel:
    credentials_exception = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        headers={'WWW-Authenticate': 'Bearer'},
    )
    print(f'check_device_token: {token}')
    db = Database()

    try:
        payload = jwt.decode(token, DEVICE_SECRET_KEY, algorithms=['HS256'])
        device_id: str = payload.get('sub')
        if device_id is None:
            raise credentials_exception

    except JWTError:
        raise credentials_exception

    device = await db.get_device(device_id)
    if device is None:
        raise credentials_exception

    if device.status != DeviceStatus.ACTIVE:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail='access forbidden'
        )

    return device



def create_web_token(username: str) -> str:
    to_encode = {'sub': username}
    encoded_jwt = jwt.encode(to_encode, WEB_SECRET_KEY, algorithm='HS256')
    return encoded_jwt


async def check_web_token(token: str | None = Cookie(default=None)) -> UserModel:
    credentials_exception = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        headers={'WWW-Authenticate': 'Bearer'},
    )
    db = Database()

    if not token:
        raise credentials_exception

    try:
        payload = jwt.decode(token, WEB_SECRET_KEY, algorithms=['HS256'])
        username: str = payload.get('sub')
        if username is None:
            raise credentials_exception

    except JWTError:
        raise credentials_exception

    user = await db.get_user(username)
    if user is None:
        raise credentials_exception

    return user


class RoleChecker:
    def __init__(self, allowed_roles: List[Role]):
        self.allowed_roles = allowed_roles

    def __call__(self, current_user: UserModel = Depends(check_web_token)) -> UserModel:
        if current_user.role not in self.allowed_roles:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail='Недостаточно прав для выполнения операции'
            )
        return current_user


allow_sysadmin = RoleChecker([Role.SYSADMIN])
allow_admins = RoleChecker([Role.SYSADMIN, Role.ADMIN])
allow_all_users = RoleChecker([Role.SYSADMIN, Role.ADMIN, Role.AUDITOR])
