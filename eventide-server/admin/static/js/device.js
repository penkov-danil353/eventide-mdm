let params = new URL(document.location.toString()).searchParams;
const device_id = params.get('id');


async function fetchWithAuth(url, options = {}) {
    const response = await fetch(url, options);

    if (response.status === 401) {
        window.location.href = 'login.html';
        throw new Error('Unauthorized');
    }

    return response;
}

function formatBytes(bytes) {
    if (!bytes) return '0 GB';
    return (bytes / 1024 / 1024 / 1024).toFixed(2) + ' GB';
}


function getCommandTypes(deviceId) {
    return fetchWithAuth(`/panel/web_api/v1/device_commands/${deviceId}/types`)
        .then(response => response.json())
}

function getDeviceDetails(deviceId) {
    return fetchWithAuth(`/panel/web_api/v1/device/${deviceId}`)
        .then(response => response.json())
}

function getDeviceCommands(deviceId) {
    return fetchWithAuth(`/panel/web_api/v1/device_commands/${deviceId}`)
        .then(response => response.json())
}

function createCommand(deviceId, type, payload) {
    const requestBody = {
        type: type,
        payload: payload
    };
    const options = {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify(requestBody)
    };
    return fetchWithAuth(`/panel/web_api/v1/device_commands/${deviceId}/create`, options)
        .then(response => response.json())
}


const COMMAND_SCHEMAS = {
    'lock_device': [],
    'wipe_device': [
        { name: 'wipe_sd_card', label: 'Выполнять очистку SD-карты', type: 'checkbox' }
    ],
    'reboot_device': [
        { name: 'delay_seconds', label: 'Задержка (сек)', type: 'number', placeholder: '3' }
    ],
    'send_notification': [
        { name: 'title', label: 'Заголовок', type: 'text', required: true },
        { name: 'body', label: 'Текст', type: 'text', required: true }
    ]
};

const COMMAND_NAMES = {
    'lock_device': 'Заблокировать устройство',
    'wipe_device': 'Сбросить к заводским настройкам',
    'reboot_device': 'Перезагрузить',
    'send_notification': 'Отправить уведомление'
};

function initCommandForm(deviceData) {
    const typeSelect = document.getElementById('command-type');
    const payloadContainer = document.getElementById('command-payload-container');

    getCommandTypes(deviceData.id).then(types => {
        typeSelect.innerHTML = '<option value="" selected disabled>Выберите команду</option>';
        types.forEach(type => {
            const label = COMMAND_NAMES[type] || type;
            typeSelect.innerHTML += `<option value="${type}">${label}</option>`;
        });
    });

    typeSelect.addEventListener('change', function (e) {
        const selectedType = e.target.value;
        const schema = COMMAND_SCHEMAS[selectedType] || [];

        payloadContainer.innerHTML = '';

        schema.forEach(field => {
            const isRequired = field.required ? 'required' : '';
            if (field.type === 'checkbox') {
                payloadContainer.innerHTML += `
                    <div class="form-check mt-4">
                        <input class="form-check-input" type="checkbox" id="cmd-${field.name}">
                        <label class="form-check-label" for="cmd-${field.name}">${field.label}</label>
                    </div>`;
            } else {
                payloadContainer.innerHTML += `
                    <div class="mb-2">
                        <input type="${field.type}" class="form-control form-control-sm" id="cmd-${field.name}" placeholder="${field.placeholder || field.label}" ${isRequired}>
                    </div>`;
            }
        });
    });

    document.getElementById('command-form').addEventListener('submit', function (e) {
        e.preventDefault();

        const type = typeSelect.value;
        const schema = COMMAND_SCHEMAS[type] || [];
        let payload = null;

        if (schema.length > 0) {
            payload = {};
            schema.forEach(field => {
                const el = document.getElementById(`cmd-${field.name}`);
                if (el) {
                    if (field.type === 'checkbox') {
                        payload[field.name] = el.checked;
                    } else if (field.type === 'number') {
                        payload[field.name] = el.value ? parseInt(el.value, 10) : null;
                    } else {
                        payload[field.name] = el.value;
                    }
                }
            });

            Object.keys(payload).forEach(key => {
                if (payload[key] === null) delete payload[key];
            });
        }

        createCommand(deviceData.id, type, payload).then(response => {
            loadCommandHistory();
            this.reset();
            payloadContainer.innerHTML = '';
        });
    });
}

function renderCommandHistory(commands) {
    const tbody = document.getElementById('commands-table-body');
    tbody.innerHTML = '';

    if (commands.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" class="text-center text-muted py-3">История команд пуста</td></tr>';
        return;
    }

    const statusColors = {
        'pending': 'bg-warning text-dark',
        'sent': 'bg-info text-dark',
        'completed': 'bg-success',
        'failed': 'bg-danger',
        'canceled': 'bg-secondary'
    };

    const statusText = {
        'pending': 'Ожидание',
        'sent': 'Отправлено',
        'completed': 'Успешно',
        'failed': 'Ошибка',
        'canceled': 'Отмена'
    }

    commands.forEach(cmd => {
        const date = new Date(cmd.created_at).toLocaleString('ru-RU');
        const statusBadge = `<span class="badge ${statusColors[cmd.status] || 'bg-dark'}">${statusText[cmd.status]}</span>`;

        let details = '';
        if (cmd.payload) {
            details += `<div class="small"><strong>Payload:</strong> ${JSON.stringify(cmd.payload)}</div>`;
        }
        if (cmd.error_message) {
            details += `<div class="small text-danger"><strong>Ошибка:</strong> ${cmd.error_message}</div>`;
        }

        const row = `
            <tr>
                <td class="align-middle">${date}</td>
                <td class="align-middle"><code>${cmd.type}</code></td>
                <td class="align-middle">${statusBadge}</td>
                <td class="align-middle">${details || '-'}</td>
            </tr>
        `;
        tbody.innerHTML += row;
    });
}


function renderDeviceDetails(device, is_first = false) {
    document.getElementById('dev-model-header').textContent = device.model || 'Неизвестно';
    document.getElementById('dev-id-header').textContent = `ID: ${device.id}`;

    const statusClass = device.status === 'active' ? 'bg-success' : 'bg-secondary';
    document.getElementById('dev-status-badge').innerHTML = `<span class="badge ${statusClass} fs-6">${device.status.toUpperCase()}</span>`;

    document.getElementById('dev-model').textContent = device.model || '-';
    document.getElementById('dev-imei').textContent = device.identifiers.imei || '-';
    document.getElementById('dev-serial').textContent = device.identifiers.serial_number || '-';
    document.getElementById('dev-android-id').textContent = device.identifiers.android_id || '-';

    if (device.metadata) {
        const meta = device.metadata;
        document.getElementById('dev-os').textContent = `Android ${meta.os_version}` || '-';

        const batteryEl = document.getElementById('dev-battery');
        if (meta.battery_level !== null) {
            batteryEl.textContent = `${meta.battery_level}% ${meta.is_charging ? '(Заряжается)' : ''}`;
            if (meta.is_charging) {
                batteryEl.style.color = '#198754';
            }
        } else {
            batteryEl.textContent = '-';
        }

        const storageFree = formatBytes(meta.storage_free);
        const storageTotal = formatBytes(meta.storage_total);
        document.getElementById('dev-storage').textContent = `${storageFree} / ${storageTotal}`;

        const lastSeenDate = new Date(device.last_seen).toLocaleString('ru-RU');
        document.getElementById('dev-status').innerHTML = `<span class="badge rounded-pill ${statusClass}">${device.status.toUpperCase()}</span>`;
        document.getElementById('dev-last-seen').textContent = lastSeenDate;
        document.getElementById('dev-network').textContent = meta.connection_type || '-';
        document.getElementById('dev-ip').textContent = meta.local_ip || '-';

        let hours = String(Math.floor(meta.uptime_seconds / 3600));
        let minutes = String(Math.floor(meta.uptime_seconds % 3600 / 60)).padStart(2, '0');
        document.getElementById('dev-uptime').textContent = `${hours}:${minutes} ч.`;

        const appsBody = document.getElementById('apps-table-body');
        appsBody.innerHTML = '';
        meta.installed_apps.forEach(app => {
            appsBody.innerHTML += `
                    <tr>
                        <td><strong>${app.app_name}</strong></td>
                        <td class="text-muted">${app.package_name}</td>
                        <td>${app.version_name}</td>
                        <td>${app.is_system ? '<span class="badge bg-secondary">System</span>' : '<span class="badge bg-primary">User</span>'}</td>
                    </tr>
                `;
        });
    }
    if (is_first) {
        initCommandForm(device);
    }
    loadCommandHistory(device.id);
    loadDevicePolicy(device);
}


function getDeviceResolvedPolicy(deviceId) {
    return fetchWithAuth(`/panel/web_api/v1/device/${deviceId}/resolved_policy`)
        .then(response => response.json());
}

function loadDevicePolicy(device) {
    getDeviceResolvedPolicy(device.id).then(data => {
        const jsonDisplay = document.getElementById('policy-json-display');
        const statusContainer = document.getElementById('policy-status-container');

        if (!data || !data.config) {
            jsonDisplay.textContent = 'Политики для данного устройства отсутствуют.';
            statusContainer.innerHTML = '<span class="badge bg-secondary">Пустая конфигурация</span>';
            return;
        }
        jsonDisplay.textContent = JSON.stringify(data.config, null, 2);

        const serverHash = data.hash;
        const deviceHash = device.applied_policy_version ? device.applied_policy_version : null;

        if (deviceHash && serverHash.toLowerCase() === deviceHash.toLowerCase()) {
            statusContainer.innerHTML = `
                <span class="badge bg-success" title="Хэш: ${serverHash}">
                    Применена
                </span>`;
        } else {
            statusContainer.innerHTML = `
                <span class="badge bg-warning text-dark" title="Ожидается: ${serverHash}\nНа устройстве: ${deviceHash || 'нет'}">
                    Ожидает применения
                </span>`;
        }
    }).catch(error => {
        console.error('Ошибка загрузки политики устройства:', error);
        document.getElementById('policy-json-display').textContent = 'Ошибка при загрузке данных с сервера.';
    });
}

function loadCommandHistory() {
    getDeviceCommands(device_id).then(commands => {
        renderCommandHistory(commands)
    })
}

function updateInfo(is_first = false) {
    getDeviceDetails(device_id).then(r => {
        renderDeviceDetails(r, is_first)
    });
}

updateInfo(true);
setInterval(updateInfo, 5 * 1000);
