"use strict";
const $ = (selector) => document.querySelector(selector);
const escapeHtml = (value) =>
  String(value ?? "").replace(
    /[&<>"']/g,
    (c) =>
      ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[
        c
      ],
  );
const state = {
  tokens: null,
  user: null,
  categories: [],
  page: 0,
  view: "requests",
  requests: [],
  filters: new URLSearchParams(),
};
const statusNames = {
  NEW: "Новая",
  IN_PROGRESS: "В работе",
  WAITING: "Ожидание",
  RESOLVED: "Решена",
  CLOSED: "Закрыта",
};
const priorities = { LOW: "Низкий", MEDIUM: "Средний", HIGH: "Высокий" };
const roles = {
  CLIENT: "Клиент",
  EXECUTOR: "Исполнитель",
  ADMIN: "Администратор",
};
let refreshPromise = null;
function message(text, error = false) {
  $("#message").textContent = text;
  $("#message").className = error ? "error" : "";
  $("#message").hidden = false;
  clearTimeout(message.timer);
  message.timer = setTimeout(() => ($("#message").hidden = true), 7000);
}
function saveTokens(tokens) {
  state.tokens = tokens;
  state.user = tokens.user;
  sessionStorage.setItem("it-session", JSON.stringify(tokens));
}
async function api(path, options = {}, retry = true) {
  const headers = new Headers(options.headers || {});
  if (state.tokens && !["/api/auth/login", "/api/auth/refresh"].includes(path))
    headers.set("Authorization", "Bearer " + state.tokens.accessToken);
  if (options.body && !(options.body instanceof FormData))
    headers.set("Content-Type", "application/json");
  const response = await fetch(path, { ...options, headers });
  if (
    response.status === 401 &&
    state.tokens?.refreshToken &&
    retry &&
    !["/api/auth/login", "/api/auth/refresh"].includes(path)
  ) {
    if (!refreshPromise)
      refreshPromise = fetch("/api/auth/refresh", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ refreshToken: state.tokens.refreshToken }),
      })
        .then(async (r) => {
          if (!r.ok) throw Error("Сессия завершена. Войдите снова");
          saveTokens(await r.json());
        })
        .finally(() => (refreshPromise = null));
    try {
      await refreshPromise;
      return api(path, options, false);
    } catch (error) {
      showLogin();
      throw error;
    }
  }
  if (!response.ok) {
    let body;
    try {
      body = await response.json();
    } catch {
      body = {};
    }
    throw Error(body.message || body.error || "HTTP " + response.status);
  }
  if (response.status === 204 || response.headers.get("content-length") === "0")
    return null;
  if (response.headers.get("Content-Type")?.startsWith("text/csv")) {
    return response.blob();
  }
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}
const post = (path, data) =>
  api(path, { method: "POST", body: JSON.stringify(data) });
function showLogin() {
  state.tokens = null;
  state.user = null;
  sessionStorage.removeItem("it-session");
  $("#loginPanel").hidden = false;
  $("#workspace").hidden = true;
  $("#logout").hidden = true;
  $("#identity").textContent = "";
}
async function enter() {
  $("#loginPanel").hidden = true;
  $("#workspace").hidden = false;
  $("#logout").hidden = false;
  $("#identity").textContent =
    state.user.fullName + " · " + roles[state.user.role];
  document
    .querySelectorAll("[data-admin]")
    .forEach((el) => (el.hidden = state.user.role !== "ADMIN"));
  if (state.user.mustChangePassword) {
    await render("password");
    message("Задайте свой пароль перед началом работы");
    return;
  }
  state.categories = await api("/api/categories");
  await render("requests");
}
$("#loginForm").onsubmit = async (e) => {
  e.preventDefault();
  const button = e.submitter;
  button.disabled = true;
  try {
    const data = Object.fromEntries(new FormData(e.target));
    saveTokens(await post("/api/auth/login", data));
    e.target.password.value = "";
    await enter();
  } catch (error) {
    message(error.message, true);
  } finally {
    button.disabled = false;
  }
};
$("#logout").onclick = async () => {
  try {
    await post("/api/auth/logout", {});
  } catch (error) {
    message(error.message, true);
  }
  showLogin();
};
$("#nav").onclick = (e) => {
  if (e.target.dataset.view)
    render(e.target.dataset.view).catch((error) =>
      message(error.message, true),
    );
};
$("#closeModal").onclick = () => $("#modal").close();
function modal(html) {
  $("#modalBody").innerHTML = html;
  if (!$("#modal").open) $("#modal").showModal();
}
const options = (map, selected) =>
  Object.entries(map)
    .map(
      ([v, label]) =>
        `<option value="${escapeHtml(v)}" ${String(selected) === v ? "selected" : ""}>${escapeHtml(label)}</option>`,
    )
    .join("");
const categoryOptions = (selected, all = false) =>
  `${all ? '<option value="">Все категории</option>' : ""}` +
  state.categories
    .filter((c) => all || c.active || c.id === selected)
    .map(
      (c) =>
        `<option value="${c.id}" ${c.id === selected ? "selected" : ""}>${escapeHtml(c.name)}${c.active ? "" : " (отключена)"}</option>`,
    )
    .join("");
function emptyRow(columns) {
  return `<tr><td colspan="${columns}" class="empty">Записей пока нет</td></tr>`;
}
async function render(view) {
  state.view = view;
  document
    .querySelectorAll("#nav [data-view]")
    .forEach((b) => b.classList.toggle("selected", b.dataset.view === view));
  if (state.user.mustChangePassword && view !== "password")
    throw Error("Сначала смените временный пароль");
  const handlers = {
    requests: renderRequests,
    categories: renderCategories,
    users: () => renderUsers(0),
    analytics: renderAnalytics,
    import: renderImport,
    audit: () => renderAudit(0),
    password: renderPassword,
    swagger: renderSwagger,
  };
  await handlers[view]();
}
async function renderRequests() {
  $("#content").innerHTML =
    `<div class="heading"><div><p class="eyebrow">ОБРАЩЕНИЯ</p><h1>Заявки поддержки</h1></div><div><button id="export">Экспорт CSV</button> <button class="primary" id="newRequest">Новая заявка</button></div></div>
 <form id="filters" class="panel"><div class="toolbar"><input name="search" placeholder="Поиск по заголовку и описанию"><select name="categoryId">${categoryOptions(null, true)}</select><select name="status"><option value="">Все статусы</option>${options(statusNames)}</select><select name="archived"><option value="false">Активные</option><option value="true">Архив</option><option value="all">Все записи</option></select></div>
 <div class="toolbar"><input name="tag" placeholder="Тег"><select name="booleanIndicator"><option value="">Любой признак</option><option value="true">Признак включён</option><option value="false">Признак выключен</option></select><input name="numericIndicator" type="number" step="0.01" placeholder="Числовой показатель"><select name="numericOp">${options({ EQ: "=", GT: ">", GTE: "≥", LT: "<", LTE: "≤" })}</select><input name="computedIndicator" type="number" step="0.01" placeholder="Вычисляемый показатель"></div>
 <div class="toolbar"><select name="sortBy">${options({ createdAt: "По дате создания", title: "По заголовку", priority: "По приоритету", numericIndicator: "По числу", requestNumber: "По номеру" })}</select><select name="direction">${options({ DESC: "По убыванию", ASC: "По возрастанию" })}</select><button class="primary">Применить</button><button type="reset">Сбросить</button><button type="button" id="reload">Обновить</button></div></form>
 <div class="toolbar" style="margin-top:18px"><select id="bulkAction">${options({ ARCHIVE: "В архив", RESTORE: "Восстановить", CHANGE_STATUS: "Изменить статус", ADD_TAG: "Добавить тег", REMOVE_TAG: "Удалить тег" })}</select><button id="bulk">К выбранным</button><span id="total" class="muted"></span></div><div class="table-wrap"><table><thead><tr><th><input id="selectAll" type="checkbox" aria-label="Выбрать все"></th><th>Номер</th><th>Заголовок</th><th>Категория</th><th>Статус</th><th>Приоритет</th><th>Показатель</th><th>Действия</th></tr></thead><tbody id="requestRows"></tbody></table></div><div class="pager"><button id="previous">← Назад</button><span id="pageInfo"></span><button id="next">Далее →</button></div>`;
  for (const [name, value] of state.filters) {
    const el = $("#filters").elements.namedItem(name);
    if (el) el.value = value;
  }
  if (state.filters.get("includeArchived") === "true") {
    $("#filters").elements.namedItem("archived").value = "all";
  }

  $("#filters").onsubmit = (e) => {
    e.preventDefault();
    state.page = 0;
    state.filters = new URLSearchParams();
    for (const [key, value] of new FormData(e.target)) {
      if (value !== "" && key !== "numericOp") state.filters.set(key, value);
    }
    if (state.filters.get("archived") === "all") {
      state.filters.delete("archived");
      state.filters.set("includeArchived", "true");
    }
    if (state.filters.has("numericIndicator"))
      state.filters.set("numericOp", e.target.numericOp.value);
    loadRequests().catch((e) => message(e.message, true));
  };
  $("#filters").onreset = () => {
    state.filters = new URLSearchParams();
    state.page = 0;
    setTimeout(() => loadRequests().catch((e) => message(e.message, true)), 0);
  };
  $("#reload").onclick = () =>
    loadRequests().catch((e) => message(e.message, true));
  $("#previous").onclick = () => {
    state.page--;
    loadRequests().catch((e) => message(e.message, true));
  };
  $("#next").onclick = () => {
    state.page++;
    loadRequests().catch((e) => message(e.message, true));
  };
  $("#newRequest").onclick = () => requestForm();
  $("#export").onclick = exportCsv;
  $("#bulk").onclick = bulk;
  $("#selectAll").onchange = (e) =>
    document
      .querySelectorAll(".rowCheck")
      .forEach((c) => (c.checked = e.target.checked));
  await loadRequests();
}
async function loadRequests() {
  const query = new URLSearchParams(state.filters);
  query.set("page", state.page);
  query.set("size", "12");
  const data = await api("/api/requests?" + query);
  state.requests = data.items;
  $("#total").textContent = `Найдено ${data.totalElements}`;
  $("#pageInfo").textContent =
    `Страница ${data.page + 1} из ${Math.max(1, data.totalPages)}`;
  $("#previous").disabled = state.page === 0;
  $("#next").disabled = state.page + 1 >= data.totalPages;
  $("#requestRows").innerHTML =
    data.items
      .map(
        (r) =>
          `<tr><td><input class="rowCheck" type="checkbox" value="${r.publicId}" aria-label="Выбрать заявку ${r.requestNumber}"></td><td>#${r.requestNumber}</td><td><a class="link" data-open="${r.publicId}">${escapeHtml(r.title)}</a>${r.archived ? ' <span class="badge">Архив</span>' : ""}</td><td>${escapeHtml(r.categoryName)}</td><td><span class="badge ${r.status}">${statusNames[r.status]}</span></td><td><span class="badge ${r.priority}">${priorities[r.priority]}</span></td><td>${escapeHtml(r.numericIndicator)} / ${escapeHtml(r.computedIndicator)}</td><td class="actions"><button data-edit="${r.publicId}">Изменить</button><button data-archive="${r.publicId}">${r.archived ? "Вернуть" : "В архив"}</button></td></tr>`,
      )
      .join("") || emptyRow(8);
  $("#requestRows").onclick = async (e) => {
    try {
      if (e.target.dataset.open) await notes(e.target.dataset.open);
      if (e.target.dataset.edit)
        requestForm(
          state.requests.find((r) => r.publicId === e.target.dataset.edit),
        );
      if (e.target.dataset.archive) {
        const r = state.requests.find(
          (r) => r.publicId === e.target.dataset.archive,
        );
        if (
          confirm(
            r.archived ? "Восстановить заявку?" : "Переместить заявку в архив?",
          )
        ) {
          await api(
            `/api/requests/${r.publicId}/${r.archived ? "restore" : "archive"}`,
            { method: "PATCH" },
          );
          await loadRequests();
        }
      }
    } catch (error) {
      message(error.message, true);
    }
  };
}
function requestForm(r) {
  modal(
    `<h2>${r ? "Редактирование #" + r.requestNumber : "Новая заявка"}</h2><form id="requestForm"><label>Заголовок<input name="title" required minlength="3" maxlength="150" value="${escapeHtml(r?.title)}"></label><label>Описание<textarea name="description" required>${escapeHtml(r?.description)}</textarea></label><div class="two"><label>Категория<select name="categoryId">${categoryOptions(r?.categoryId)}</select></label><label>Приоритет<select name="priority">${options(priorities, r?.priority || "MEDIUM")}</select></label></div>${r ? `<label>Статус<select name="status">${options(statusNames, r.status)}</select></label>` : ""}<div class="two"><label>Числовой показатель<input name="numericIndicator" type="number" step="0.01" value="${escapeHtml(r?.numericIndicator)}"></label><label>Теги через ;<input name="tags" value="${escapeHtml(r?.tags?.join(";"))}"></label></div><label class="check"><input name="booleanIndicator" type="checkbox" ${r?.booleanIndicator ? "checked" : ""}>Включить показатель в расчёт</label>${r ? `<label>Оценка закрытой заявки (1–5)<input name="rating" type="number" min="1" max="5" value="${escapeHtml(r.rating)}"></label>` : ""}<button class="primary">Сохранить</button></form>`,
  );
  $("#requestForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      const f = e.target;
      const data = {
        title: f.title.value,
        description: f.description.value,
        categoryId: Number(f.categoryId.value),
        priority: f.priority.value,
        numericIndicator:
          f.numericIndicator.value === ""
            ? null
            : Number(f.numericIndicator.value),
        booleanIndicator: f.booleanIndicator.checked,
        tags: f.tags.value
          .split(";")
          .map((t) => t.trim())
          .filter(Boolean),
      };
      if (r)
        Object.assign(data, {
          version: r.version,
          status: f.status.value,
          rating: f.rating.value ? Number(f.rating.value) : null,
        });
      await api("/api/requests" + (r ? "/" + r.publicId : ""), {
        method: r ? "PUT" : "POST",
        body: JSON.stringify(data),
      });
      $("#modal").close();
      await loadRequests();
      message("Заявка сохранена");
    } catch (error) {
      message(error.message, true);
    }
  };
}
async function notes(id) {
  const [r, list] = await Promise.all([
    api("/api/requests/" + id),
    api("/api/requests/" + id + "/notes"),
  ]);
  modal(
    `<h2>#${r.requestNumber} · ${escapeHtml(r.title)}</h2><p>${escapeHtml(r.description)}</p><p class="muted">Создана ${new Date(r.createdAt).toLocaleString()} · Версия ${r.version}</p><p>Теги: ${escapeHtml(r.tags.join(", ") || "—")}</p><h3>Заметки</h3><div id="noteList">${list.map((n) => `<div class="note"><small>${escapeHtml(n.authorName)} · ${new Date(n.createdAt).toLocaleString()} ${n.pinned ? "· Закреплена" : ""}</small><p>${escapeHtml(n.text)}</p><button data-pin="${n.id}" data-pinned="${n.pinned}">${n.pinned ? "Открепить" : "Закрепить"}</button><button data-note-edit="${n.id}">Изменить</button><button data-note-delete="${n.id}">Удалить</button></div>`).join("") || '<p class="muted">Заметок пока нет</p>'}</div><form id="noteForm"><label>Новая заметка<textarea name="text" required></textarea></label><button>Добавить</button></form>${state.user.role === "ADMIN" && r.archived ? '<button class="danger" id="permanent">Удалить навсегда</button>' : ""}`,
  );
  $("#noteForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      await post(`/api/requests/${id}/notes`, { text: e.target.text.value });
      await notes(id);
    } catch (error) {
      message(error.message, true);
    }
  };
  $("#noteList").onclick = async (e) => {
    try {
      if (e.target.dataset.pin)
        await api(
          `/api/requests/${id}/notes/${e.target.dataset.pin}/${e.target.dataset.pinned === "true" ? "unpin" : "pin"}`,
          { method: "PATCH" },
        );
      else if (e.target.dataset.noteDelete) {
        if (!confirm("Удалить заметку?")) return;
        await api(`/api/requests/${id}/notes/${e.target.dataset.noteDelete}`, {
          method: "DELETE",
        });
      } else if (e.target.dataset.noteEdit) {
        const n = list.find((n) => n.id === Number(e.target.dataset.noteEdit));
        const text = prompt("Текст заметки", n.text);
        if (text === null) return;
        await api(`/api/requests/${id}/notes/${n.id}`, {
          method: "PUT",
          body: JSON.stringify({ text }),
        });
      } else return;
      await notes(id);
    } catch (error) {
      message(error.message, true);
    }
  };
  if ($("#permanent"))
    $("#permanent").onclick = async () => {
      if (confirm("Окончательно удалить заявку?"))
        try {
          await api(`/api/requests/${id}/permanent`, { method: "DELETE" });
          $("#modal").close();
          await loadRequests();
        } catch (error) {
          message(error.message, true);
        }
    };
}
async function bulk() {
  try {
    const publicIds = [...document.querySelectorAll(".rowCheck:checked")].map(
      (c) => c.value,
    );
    if (!publicIds.length) throw Error("Выберите заявки в таблице");
    const operation = $("#bulkAction").value;
    let data = { publicIds, operation };
    if (operation === "CHANGE_STATUS") {
      const status = prompt(
        "Статус: NEW, IN_PROGRESS, WAITING, RESOLVED, CLOSED",
        "IN_PROGRESS",
      );
      if (!status) return;
      data.status = status;
    }
    if (operation.includes("TAG")) {
      const tag = prompt("Тег");
      if (!tag) return;
      data.tag = tag;
    }
    const result = await post("/api/requests/bulk", data);
    await loadRequests();
    modal(
      "<h2>Результат массовой операции</h2>" +
        result
          .map(
            (r) =>
              `<p>${escapeHtml(r.publicId)} · ${escapeHtml(r.result || r.status)} · ${escapeHtml(r.message)}</p>`,
          )
          .join(""),
    );
  } catch (error) {
    message(error.message, true);
  }
}
async function exportCsv() {
  try {
    const blob = await api("/api/requests/export.csv?" + state.filters);
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "requests.csv";
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  } catch (error) {
    message(error.message, true);
  }
}
async function renderCategories() {
  state.categories = await api("/api/categories");
  $("#content").innerHTML =
    `<div class="heading"><h1>Категории обращений</h1>${state.user.role === "ADMIN" ? '<button id="addCategory" class="primary">Новая категория</button>' : ""}</div><div class="table-wrap"><table><thead><tr><th>Код</th><th>Название</th><th>Состояние</th><th>Действия</th></tr></thead><tbody>${state.categories.map((c) => `<tr><td>${escapeHtml(c.code)}</td><td>${escapeHtml(c.name)}</td><td>${c.active ? "Включена" : "Отключена"}</td><td>${state.user.role === "ADMIN" ? `<button data-category-edit="${c.id}">Изменить</button><button data-category-toggle="${c.id}">${c.active ? "Отключить" : "Включить"}</button>` : ""}</td></tr>`).join("")}</tbody></table></div>`;
  if ($("#addCategory")) $("#addCategory").onclick = () => categoryForm();
  $("#content").onclick = async (e) => {
    try {
      if (e.target.dataset.categoryEdit)
        categoryForm(
          state.categories.find(
            (c) => c.id === Number(e.target.dataset.categoryEdit),
          ),
        );
      if (e.target.dataset.categoryToggle) {
        const c = state.categories.find(
          (c) => c.id === Number(e.target.dataset.categoryToggle),
        );
        await api(
          `/api/categories/${c.id}/${c.active ? "deactivate" : "activate"}`,
          { method: "PATCH" },
        );
        await renderCategories();
      }
    } catch (error) {
      message(error.message, true);
    }
  };
}
function categoryForm(c) {
  modal(
    `<h2>Категория</h2><form id="categoryForm"><label>Код<input name="code" required maxlength="50" value="${escapeHtml(c?.code)}"></label><label>Название<input name="label" required maxlength="100" value="${escapeHtml(c?.name)}"></label><button class="primary">Сохранить</button></form>`,
  );
  $("#categoryForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      await api("/api/categories" + (c ? "/" + c.id : ""), {
        method: c ? "PUT" : "POST",
        body: JSON.stringify({
          code: e.target.code.value,
          name: e.target.label.value,
        }),
      });
      $("#modal").close();
      await renderCategories();
    } catch (error) {
      message(error.message, true);
    }
  };
}
async function renderUsers(page) {
  const data = await api("/api/admin/users?page=" + page);
  $("#content").innerHTML =
    `<div class="heading"><h1>Пользователи</h1><button id="newUser" class="primary">Создать учётку</button></div><p class="muted">Новый пользователь получает временный пароль и меняет его при первом входе.</p><div class="table-wrap"><table><thead><tr><th>Логин</th><th>Имя</th><th>Email</th><th>Роль</th><th>Активность</th><th>Действия</th></tr></thead><tbody>${data.content.map((u) => `<tr><td>${escapeHtml(u.username)}</td><td>${escapeHtml(u.fullName)}</td><td>${escapeHtml(u.email)}</td><td>${roles[u.role]}</td><td>${u.active ? "Активен" : "Отключён"}${u.mustChangePassword ? " · Временный пароль" : ""}</td><td><button data-user-edit="${u.id}">Изменить</button><button data-user-reset="${u.id}">Сбросить пароль</button></td></tr>`).join("")}</tbody></table></div><div class="pager"><button id="usersPrev" ${page === 0 ? "disabled" : ""}>← Назад</button><span>${page + 1} / ${Math.max(1, data.totalPages)}</span><button id="usersNext" ${page + 1 >= data.totalPages ? "disabled" : ""}>Далее →</button></div>`;
  $("#newUser").onclick = () => userForm();
  $("#usersPrev").onclick = () =>
    renderUsers(page - 1).catch((e) => message(e.message, true));
  $("#usersNext").onclick = () =>
    renderUsers(page + 1).catch((e) => message(e.message, true));
  $("#content").onclick = async (e) => {
    try {
      if (e.target.dataset.userEdit)
        userForm(
          data.content.find((u) => u.id === Number(e.target.dataset.userEdit)),
        );
      if (e.target.dataset.userReset)
        passwordReset(Number(e.target.dataset.userReset));
    } catch (error) {
      message(error.message, true);
    }
  };
}
function userForm(u) {
  modal(
    `<h2>${u ? "Изменить учётку" : "Новая учётка"}</h2><form id="userForm"><label>Логин<input name="username" required minlength="3" maxlength="50" value="${escapeHtml(u?.username)}"></label><label>Имя<input name="fullName" required maxlength="100" value="${escapeHtml(u?.fullName)}"></label><label>Email<input name="email" type="email" required maxlength="100" value="${escapeHtml(u?.email)}"></label><label>Роль<select name="role">${options(roles, u?.role || "CLIENT")}</select></label><label class="check"><input name="active" type="checkbox" ${!u || u.active ? "checked" : ""}>Учётка активна</label>${u ? "" : '<label>Временный пароль<input name="temporaryPassword" type="password" required minlength="12" autocomplete="new-password"></label>'}<button class="primary">Сохранить</button></form>`,
  );
  $("#userForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      const f = e.target;
      const input = {
        username: f.username.value,
        fullName: f.fullName.value,
        email: f.email.value,
        role: f.role.value,
        active: f.active.checked,
        temporaryPassword: u ? null : f.temporaryPassword.value,
      };
      await api("/api/admin/users" + (u ? "/" + u.id : ""), {
        method: u ? "PUT" : "POST",
        body: JSON.stringify(input),
      });
      $("#modal").close();
      await renderUsers(0);
      message(
        "Учётка сохранена. Изменение существующей учётки завершает её сессии",
      );
    } catch (error) {
      message(error.message, true);
    }
  };
}
function passwordReset(id) {
  modal(
    '<h2>Сброс пароля</h2><form id="resetForm"><label>Новый временный пароль<input name="password" type="password" required minlength="12" autocomplete="new-password"></label><button class="primary">Сбросить</button></form>',
  );
  $("#resetForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      await post(`/api/admin/users/${id}/reset-password`, {
        temporaryPassword: e.target.password.value,
      });
      $("#modal").close();
      message("Пароль сброшен. Пользователь должен сменить его при входе");
    } catch (error) {
      message(error.message, true);
    }
  };
}
async function renderAnalytics() {
  const d = await api("/api/analytics/summary");
  const labels = {
    total: "Всего заявок",
    active: "Активные",
    archived: "В архиве",
    flagged: "Признак включён",
    average: "Среднее значение",
  };
  $("#content").innerHTML =
    '<h1>Аналитика поддержки</h1><p class="muted">Сводка по текущей базе обращений</p><div class="grid">' +
    Object.entries(labels)
      .map(
        ([key, label]) =>
          `<div class="card">${label}<span class="metric">${Number(d[key]).toLocaleString("ru-RU", { maximumFractionDigits: 2 })}</span></div>`,
      )
      .join("") +
    '</div><div class="grid">' +
    [
      ["byCategory", "По категориям"],
      ["byStatus", "По статусам"],
      ["byComputedIndicator", "По вычисляемому показателю"],
    ]
      .map(
        ([key, label]) =>
          `<div class="card"><h2>${label}</h2>${d[key].map((r) => `<p>${escapeHtml(statusNames[r.label] ?? r.label ?? "Не задано")} <strong style="float:right">${r.count}</strong></p>`).join("") || '<p class="muted">Нет данных</p>'}</div>`,
      )
      .join("") +
    "</div>";
}
function renderPassword() {
  $("#content").innerHTML =
    '<div class="card login" style="margin:0"><h1>Смена пароля</h1><p class="muted">Минимум 12 символов, максимум 72 байта UTF-8.</p><form id="passwordForm"><label>Текущий пароль<input name="currentPassword" type="password" required autocomplete="current-password"></label><label>Новый пароль<input name="newPassword" type="password" minlength="12" required autocomplete="new-password"></label><button class="primary">Сохранить пароль</button></form></div>';
  $("#passwordForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      saveTokens(
        await post(
          "/api/auth/change-password",
          Object.fromEntries(new FormData(e.target)),
        ),
      );
      await enter();
      message("Пароль изменён");
    } catch (error) {
      message(error.message, true);
    }
  };
}
function renderImport() {
  let previewId = null;
  $("#content").innerHTML =
    '<h1>Импорт CSV</h1><p class="muted">Сначала проверяем файл. Применение сохраняет корректные строки в одной транзакции. Лимит — 1000 строк / 2 МБ.</p><div class="panel"><p>UTF-8, разделитель — запятая. Категория — её код или название. Теги разделяются точкой с запятой.</p><pre>externalCode,title,description,category,status,priority,numericIndicator,booleanIndicator,tags\nDEMO-001,Настроить VPN,Нет подключения к VPN,NETWORK,NEW,HIGH,120,true,vpn;сеть</pre><form id="previewForm"><label>Файл CSV<input name="file" type="file" accept=".csv,text/csv" required></label><button>Проверить файл</button></form><div id="previewResult"></div><form id="applyForm" hidden><label>Режим<select name="mode"><option value="NEW_ONLY">Только новые внешние коды</option><option value="UPSERT">Создать или обновить по внешнему коду</option></select></label><button class="primary">Применить проверенные строки</button></form></div>';
  $("#previewForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      const d = await api("/api/requests/import/preview", {
        method: "POST",
        body: new FormData(e.target),
      });
      previewId = d.previewId;
      $("#previewResult").innerHTML =
        `<p>Корректных: <strong>${d.validCount}</strong>. Ошибок: <strong>${d.errorCount}</strong>.</p>` +
        d.errors
          .map((r) => `<p>Строка ${r.line}: ${escapeHtml(r.message)}</p>`)
          .join("");
      $("#applyForm").hidden = d.validCount === 0;
    } catch (error) {
      message(error.message, true);
    }
  };
  $("#applyForm").onsubmit = async (e) => {
    e.preventDefault();
    try {
      const d = await post("/api/requests/import/apply", {
        previewId,
        mode: e.target.mode.value,
      });
      $("#applyForm").hidden = true;
      message(
        `Создано ${d.created}, обновлено ${d.updated}, пропущено ${d.skipped}`,
      );
    } catch (error) {
      message(error.message, true);
    }
  };
}
async function renderAudit(page, search = "") {
  const q = new URLSearchParams({ page, search });
  const d = await api("/api/admin/audit?" + q);
  $("#content").innerHTML =
    `<h1>Журнал аудита</h1><form id="auditSearch" class="toolbar"><input name="search" placeholder="Пользователь, событие или адрес" value="${escapeHtml(search)}"><button>Найти</button></form><p class="muted">Найдено ${d.totalElements}</p><div class="table-wrap"><table><thead><tr><th>Время</th><th>Пользователь</th><th>Событие</th><th>Описание</th><th>Correlation ID</th></tr></thead><tbody>${d.content.map((r) => `<tr><td>${new Date(r.created_at).toLocaleString()}</td><td>${escapeHtml(r.username || "Гость")}</td><td>${escapeHtml(r.event_type)}</td><td>${escapeHtml(r.description)}</td><td>${escapeHtml(r.correlation_id)}</td></tr>`).join("") || emptyRow(5)}</tbody></table></div><div class="pager"><button id="auditPrev" ${page === 0 ? "disabled" : ""}>← Назад</button><span>${page + 1}</span><button id="auditNext" ${(page + 1) * 30 >= d.totalElements ? "disabled" : ""}>Далее →</button></div>`;
  $("#auditSearch").onsubmit = (e) => {
    e.preventDefault();
    renderAudit(0, e.target.search.value).catch((e) =>
      message(e.message, true),
    );
  };
  $("#auditPrev").onclick = () =>
    renderAudit(page - 1, search).catch((e) => message(e.message, true));
  $("#auditNext").onclick = () =>
    renderAudit(page + 1, search).catch((e) => message(e.message, true));
}
async function renderSwagger() {
  const docs = await api("/v3/api-docs");
  $("#content").innerHTML =
    '<h1>REST API · OpenAPI</h1><p><a class="link" href="/swagger-ui.html" target="_blank">Открыть интерактивный Swagger</a></p><p class="muted">Спецификация доступна администратору. Все защищённые запросы используют Authorization: Bearer &lt;accessToken&gt;.</p><div class="table-wrap"><table><thead><tr><th>Метод</th><th>Путь</th><th>Операция</th></tr></thead><tbody>' +
    Object.entries(docs.paths)
      .flatMap(([path, methods]) =>
        Object.entries(methods).map(
          ([method, spec]) =>
            `<tr><td><span class="badge">${method.toUpperCase()}</span></td><td><code>${escapeHtml(path)}</code></td><td>${escapeHtml(spec.summary || spec.operationId)}</td></tr>`,
        ),
      )
      .join("") +
    "</tbody></table></div>";
}
(async () => {
  try {
    const saved = sessionStorage.getItem("it-session");
    if (saved) {
      state.tokens = JSON.parse(saved);
      try {
        state.user = await api("/api/auth/me");
      } catch {
        saveTokens(
          await post("/api/auth/refresh", {
            refreshToken: state.tokens.refreshToken,
          }),
        );
      }
      await enter();
    }
  } catch (error) {
    showLogin();
    message(error.message, true);
  }
})();
