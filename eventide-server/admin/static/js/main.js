async function fetchWithAuth(url, options = {}) {
    const response = await fetch(url, options);

    if (response.status === 401) {
        window.location.href = 'login.html';
        throw new Error('Unauthorized');
    }

    return response;
}

function getStatusBadge(status) {
    const badges = {
        'active': '<span class="badge text-bg-success">Активен</span>',
        'blocked': '<span class="badge text-bg-danger">Заблокирован</span>',
        'unenrolled': '<span class="badge text-bg-secondary">Добавлен</span>'
    };
    return badges[status] || `<span class="badge text-bg-dark">${status}</span>`;
}

function renderDevices(devices) {
    const tbody = document.getElementById('devices-table-body');
    tbody.innerHTML = '';

    devices.forEach(device => {
        const date = new Date(device.last_seen).toLocaleString('ru-RU');
        const row = `
                <tr>
                    <td>
                        <strong>${device.model || 'Неизвестно'}</strong><br>
                    </td>
                    <td class="align-middle">${getStatusBadge(device.status)}</td>
                    <td class="align-middle">Android ${device.metadata?.os_version || '-'}</td>
                    <td class="align-middle">${date}</td>
                    <td class="align-middle">
                        <a href="device.html?id=${device.id}" class="btn btn-sm btn-outline-primary">Детали</a>
                    </td>
                </tr>
            `;
        tbody.innerHTML += row;
    });
}

function getAndUpdateDevices() {
    return fetchWithAuth('/panel/web_api/v1/devices')
        .then(response => response.json())
        .then(data => renderDevices(data));
}



document.addEventListener('DOMContentLoaded', function() {
    const addDeviceModal = document.getElementById('addDeviceModal');
    if (!addDeviceModal) return;

    const qrImage = document.getElementById('qr-image');
    const qrLoading = document.getElementById('qr-loading');
    const qrError = document.getElementById('qr-error');

    addDeviceModal.addEventListener('show.bs.modal', async function () {
        qrImage.classList.add('d-none');
        qrError.classList.add('d-none');
        qrLoading.classList.remove('d-none');

        try {
            const response = await fetchWithAuth('/panel/web_api/v1/qrcode');
            const blob = await response.blob();

            qrImage.src = URL.createObjectURL(blob);
            qrImage.onload = () => {
                qrLoading.classList.add('d-none');
                qrImage.classList.remove('d-none');
            };

        } catch (error) {
            console.error('qr-code loading error:', error);
            qrLoading.classList.add('d-none');
            qrError.classList.remove('d-none');
            qrError.textContent = `qr-code loading error: ${error.message}`;
        }
    });

    addDeviceModal.addEventListener('hidden.bs.modal', function () {
        if (qrImage.src && qrImage.src.startsWith('blob:')) {
            URL.revokeObjectURL(qrImage.src);
            qrImage.src = '';
        }
    });

});







getAndUpdateDevices();
setInterval(getAndUpdateDevices, 5 * 1000);
