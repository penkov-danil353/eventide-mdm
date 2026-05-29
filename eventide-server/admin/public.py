import bcrypt
from fastapi import APIRouter, Response

from database import Database
from helpers import create_web_token
from models.web import WebLoginRequest

router = APIRouter(
    prefix='/panel/web_api/v1/auth'
)


@router.post('/login')
async def login(login_data: WebLoginRequest, response: Response):
    db = Database()
    user = await db.get_user(username=login_data.username)
    if user is None or not bcrypt.checkpw(password=login_data.password.encode('utf-8'), hashed_password=user.password_hash.encode('utf-8')):
        return {'status': 'error', 'message': 'invalid credentials'}

    access_token = create_web_token(username=user.username)
    response.set_cookie(key='token', value=access_token)
    return {
        'status': 'ok'
    }
