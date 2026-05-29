async function fetchWithAuth(url, options = {}) {
    const response = await fetch(url, options);

    if (response.status === 401) {
        window.location.href = 'login.html';
        throw new Error('Unauthorized');
    }

    return response;
}


let params = new URL(document.location.toString()).searchParams;
const policy_id = params.get('id');


const POLICY_SCHEMA = {
    'password_policy': [
        { name: 'minimum_length', label: 'Минимальная длина пароля', type: 'number', placeholder: '6' },
        { name: 'max_failed_passwords_for_wipe', label: 'Неверных попыток до сброса (Wipe)', type: 'number', placeholder: '0 для отключения' },
        { name: 'complexity', label: 'Сложность пароля', type: 'select', options: [
            {value: '', text: 'Не задана'},
            {value: 'LOW', text: 'Низкая (PIN)'},
            {value: 'MEDIUM', text: 'Средняя (Буквы и цифры)'},
            {value: 'HIGH', text: 'Высокая (Сложный пароль)'}
        ]}
    ],
    'restrictions': [
        { name: 'camera_disabled', label: 'Отключить камеру', type: 'checkbox' },
        { name: 'screen_capture_disabled', label: 'Запретить снимки экрана', type: 'checkbox' },
    ],
    'kiosk_mode': [
        { name: 'allowed_packages', label: 'Разрешенные пакеты (через запятую)', type: 'text', required: true },
        { name: 'auto_start_package', label: 'Приложение автозапуска', type: 'text' },
        { name: 'allow_global_actions', label: 'Включить системное меню', type: 'checkbox' }
    ]
};

const typeSelect = document.getElementById('pol-type');
const payloadContainer = document.getElementById('dynamic-payload-container');


typeSelect.addEventListener('change', (e) => {
    renderPayloadForm(e.target.value, {});
});

function renderPayloadForm(typeKey, existingData) {
    const schema = POLICY_SCHEMA[typeKey];
    if (!schema) {
        payloadContainer.innerHTML = '<div class="text-danger">Неизвестный тип политики</div>';
        return;
    }

    payloadContainer.innerHTML = '';

    schema.forEach(field => {
        const value = existingData[field.name] !== undefined ? existingData[field.name] : '';
        const isRequired = field.required ? 'required' : '';
        let inputHtml = '';

        if (field.type === 'text' || field.type === 'number') {
            inputHtml = `<input type="${field.type}" class="form-control" id="payload-${field.name}" name="${field.name}" value="${value}" placeholder="${field.placeholder || ''}" ${isRequired}>`;
        } else if (field.type === 'select') {
            let optionsHtml = field.options.map(opt =>
                `<option value="${opt.value}" ${value === opt.value ? 'selected' : ''}>${opt.text}</option>`
            ).join('');
            inputHtml = `<select class="form-select" id="payload-${field.name}" name="${field.name}" ${isRequired}>${optionsHtml}</select>`;
        } else if (field.type === 'checkbox') {
            const checked = value === true ? 'checked' : '';
            inputHtml = `
                <div class="form-check form-switch mt-2">
                    <input class="form-check-input" type="checkbox" id="payload-${field.name}" name="${field.name}" ${checked}>
                    <label class="form-check-label" for="payload-${field.name}">${field.label}</label>
                </div>`;
            payloadContainer.innerHTML += `<div class="mb-3">${inputHtml}</div>`;
            return;
        }

        payloadContainer.innerHTML += `
            <div class="mb-3">
                <label for="payload-${field.name}" class="form-label">${field.label}</label>
                ${inputHtml}
            </div>
        `;
    });
}


function getPayloadData(typeKey) {
    const schema = POLICY_SCHEMA[typeKey];
    const payload = {};

    schema.forEach(field => {
        const el = document.getElementById(`payload-${field.name}`);
        if (!el) return;

        if (field.type === 'checkbox') {
            payload[field.name] = el.checked;
        } else if (field.type === 'number') {
            payload[field.name] = el.value ? parseInt(el.value, 10) : null;
        } else if (field.type === 'text' && field.name === 'user_restrictions' || field.name === 'allowed_packages') {
            payload[field.name] = el.value ? el.value.split(',').map(s => s.trim()).filter(s => s) : [];
        } else {
            payload[field.name] = el.value ? el.value : null;
        }
    });

    Object.keys(payload).forEach(key => {
        if (payload[key] === null) delete payload[key];
    });

    return payload;
}

document.getElementById('policy-form').addEventListener('submit', function(e) {
    e.preventDefault();
    const type = typeSelect.value;

    const requestData = {
        name: document.getElementById('pol-name').value,
        priority: parseInt(document.getElementById('pol-priority').value, 10),
        type: type,
        payload: getPayloadData(type)
    };

    const url = policy_id ? `/panel/web_api/v1/policies/${policy_id}` : '/panel/web_api/v1/policies';
    const method = policy_id ? 'PUT' : 'POST';

    fetchWithAuth(url, {
        method: method,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(requestData)
    })
    .then(r => r.json())
    .then(data => {
        alert('Политика успешно сохранена');
        if (!policy_id && data.policy_id) {
            window.location.href = `policy.html?id=${data.policy_id}`;
        }
    });
});


let devicesCache = {};
let groupsCache = {};
let addAssignmentModal;

async function loadDictionaries() {
    try {
        const [devicesRes, groupsRes] = await Promise.all([
            fetchWithAuth('/panel/web_api/v1/devices').then(r => r.json()),
            fetchWithAuth('/panel/web_api/v1/groups').then(r => r.json())
        ]);

        devicesRes.forEach(d => devicesCache[d.id] = d.model || 'Неизвестное устройство');
        groupsRes.forEach(g => groupsCache[g.id] = g.name);
    } catch (e) {
        console.error("ошибка при загрузке списка устройств и групп:", e);
    }
}

function loadPolicyData() {
    fetchWithAuth(`/panel/web_api/v1/policies/${policy_id}`)
        .then(r => r.json())
        .then(data => {
            document.getElementById('policy-header').textContent = 'Редактирование политики';
            document.getElementById('pol-name').value = data.name;
            document.getElementById('pol-priority').value = data.priority;

            typeSelect.value = data.type;
            typeSelect.disabled = true; // запрет смены типа

            renderPayloadForm(data.type, data.payload);

            document.getElementById('btn-add-assignment').disabled = false;
            renderAssignments(data.assignments);
        });
}

function renderAssignments(assignments) {
    const list = document.getElementById('assignments-list');
    list.innerHTML = '';

    if (!assignments || assignments.length === 0) {
        list.innerHTML = '<li class="list-group-item text-muted text-center py-3">Нет активных назначений</li>';
        return;
    }

    assignments.forEach(assign => {
        let name = assign.target_id;
        let badge = '';

        if (assign.target_type === 'group') {
            name = groupsCache[assign.target_id] || name;
            badge = '<span class="badge bg-info text-dark me-2">Группа</span>';
        } else {
            name = devicesCache[assign.target_id] || name;
            badge = '<span class="badge bg-secondary me-2">Устройство</span>';
        }

        list.innerHTML += `
            <li class="list-group-item d-flex justify-content-between align-items-center">
                <div>
                    ${badge}<span class="small">${name}</span>
                </div>
                <button class="btn btn-sm btn-outline-danger" onclick="removeAssignment('${assign.target_id}')" title="Удалить">
                    Удалить
                </button>
            </li>
        `;
    });
}

window.removeAssignment = function(targetId) {
    if (!confirm('Удалить назначение? ')) return;

    fetchWithAuth(`/panel/web_api/v1/policies/${policy_id}/assignments/${targetId}`, {
        method: 'DELETE'
    })
    .then(r => r.json())
    .then(() => {
        loadPolicyData();
    });
};


document.addEventListener('DOMContentLoaded', () => {
    const modalEl = document.getElementById('addAssignmentModal');
    if (modalEl) {
        addAssignmentModal = new bootstrap.Modal(modalEl);
    }
});

document.getElementById('btn-add-assignment').addEventListener('click', () => {
    document.getElementById('assignment-form').reset();
    document.getElementById('assign-target').innerHTML = '<option value="" disabled selected>Выберите тип</option>';
    document.getElementById('assign-target').disabled = true;
    addAssignmentModal.show();
});

document.getElementById('assign-type').addEventListener('change', (e) => {
    const type = e.target.value;
    const targetSelect = document.getElementById('assign-target');
    targetSelect.innerHTML = '<option value="" disabled selected>Выберите цель...</option>';
    targetSelect.disabled = false;

    if (type === 'group') {
        Object.keys(groupsCache).forEach(id => {
            targetSelect.innerHTML += `<option value="${id}">${groupsCache[id]}</option>`;
        });
    } else {
        Object.keys(devicesCache).forEach(id => {
            targetSelect.innerHTML += `<option value="${id}">${devicesCache[id]}</option>`;
        });
    }
});


document.getElementById('assignment-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const targetType = document.getElementById('assign-type').value;
    const targetId = document.getElementById('assign-target').value;

    fetchWithAuth(`/panel/web_api/v1/policies/${policy_id}/assignments`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ target_type: targetType, target_id: targetId })
    })
    .then(r => r.json())
    .then(() => {
        addAssignmentModal.hide();
        loadPolicyData();
    })
    .catch(err => {
        alert("Ошибка при добавлении назначения");
    });
});


async function initPage() {
    if (policy_id) {
        await loadDictionaries();
        loadPolicyData();
    }
}

initPage();