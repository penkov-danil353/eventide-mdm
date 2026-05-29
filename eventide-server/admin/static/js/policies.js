async function fetchWithAuth(url, options = {}) {
    const response = await fetch(url, options);

    if (response.status === 401) {
        window.location.href = 'login.html';
        throw new Error('Unauthorized');
    }

    return response;
}

function getPolicyTypeBadge(type) {
    const types = {
        'password_policy': '<span class="badge bg-primary">Парольная политика</span>',
        'restrictions': '<span class="badge bg-warning text-dark">Ограничения</span>',
        'kiosk_mode': '<span class="badge bg-danger">Режим киоска</span>'
    };
    return types[type] || `<span class="badge bg-secondary">${type}</span>`;
}

function renderPolicies(policies) {
    const tbody = document.getElementById('policies-table-body');
    tbody.innerHTML = '';

    if (!policies || policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted py-4">Политики не найдены</td></tr>';
        return;
    }

    // сначала с самым высоким приоритетом, затем новые
    policies.sort((a, b) => {
        if (b.priority !== a.priority) return b.priority - a.priority;
        return new Date(b.created_at) - new Date(a.created_at);
    });

    policies.forEach(policy => {
        const date = new Date(policy.created_at).toLocaleDateString('ru-RU');
        const assignmentsCount = policy.assignments ? policy.assignments.length : 0;

        let assignmentsBadge = assignmentsCount > 0
            ? `<span class="badge bg-info text-dark">${assignmentsCount}</span>`
            : '<span class="text-muted small">Нет</span>';

        const row = `
            <tr>
                <td>
                    <strong>${policy.name}</strong>
                </td>
                <td>${getPolicyTypeBadge(policy.type)}</td>
                <td><code>${policy.priority}</code></td>
                <td>${assignmentsBadge}</td>
                <td>${date}</td>
                <td class="text-end">
                    <a href="policy.html?id=${policy._id || policy.id}" class="btn btn-sm btn-outline-primary me-1">Изменить</a>
                    <button class="btn btn-sm btn-outline-danger" onclick="deletePolicy('${policy._id || policy.id}')">Удалить</button>
                </td>
            </tr>
        `;
        tbody.innerHTML += row;
    });
}

function loadPolicies() {
    fetchWithAuth('/panel/web_api/v1/policies')
        .then(response => response.json())
        .then(data => renderPolicies(data))
        .catch(error => {
            console.error('Ошибка загрузки политик:', error);
            document.getElementById('policies-table-body').innerHTML =
                '<tr><td colspan="6" class="text-center text-danger py-4">Ошибка загрузки данных</td></tr>';
        });
}

window.deletePolicy = function(policyId) {
    if (!confirm('Удалить политику?')) {
        return;
    }

    fetchWithAuth(`/panel/web_api/v1/policies/${policyId}`, {
        method: 'DELETE'
    })
    .then(response => {
        if (response.ok) {
            loadPolicies();
        } else {
            alert('Не удалось удалить политику.');
        }
    })
    .catch(error => console.error('Ошибка при удалении:', error));
};

document.addEventListener('DOMContentLoaded', loadPolicies);