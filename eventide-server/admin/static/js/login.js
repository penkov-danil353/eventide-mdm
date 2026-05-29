document.getElementById('login-form').addEventListener('submit', async function (e) {
    e.preventDefault();

    const usernameInput = document.getElementById('username').value;
    const passwordInput = document.getElementById('password').value;
    const errorAlert = document.getElementById('error-alert');
    const loginBtn = document.getElementById('login-btn');

    errorAlert.classList.add('d-none');
    loginBtn.disabled = true;
    loginBtn.textContent = 'Авторизация...';

    try {
        const response = await fetch('/panel/web_api/v1/auth/login', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                username: usernameInput,
                password: passwordInput
            })
        });

        if (!response.ok) {
            throw new Error('Ошибка авторизации');
        }

        const data = await response.json();

        if (data.status === 'ok') {
            window.location.href = 'index.html';
        } else {
            throw new Error(data.message);
        }

    } catch (error) {
        console.error('Login error:', error);
        errorAlert.classList.remove('d-none');
        errorAlert.textContent = `Ошибка при попытке входа: ${error.message}.`;
    } finally {
        loginBtn.disabled = false;
        loginBtn.textContent = 'Войти';
    }
});
