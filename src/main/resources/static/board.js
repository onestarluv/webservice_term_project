"use strict";

const view = document.querySelector("#view");
const account = document.querySelector("#account");
const navigation = document.querySelector("#navigation");
const hero = document.querySelector("#hero");
const promote = document.querySelector("#promote");
const detail = document.querySelector("#detail");
const notice = document.querySelector("#notice");
const states = { DRAFT: "초안", PENDING: "검토 대기", PUBLISHED: "공개", REJECTED: "반려" };
const categories = {
  LECTURE: ["특강", "presentation"],
  WORKSHOP: ["워크숍", "laptop"],
  FESTIVAL: ["축제·공연", "music"],
  MEETUP: ["모임", "users-round"],
  SPORTS: ["스포츠", "trophy"],
  EXHIBITION: ["전시", "palette"]
};
const pages = {
  public: "행사 둘러보기", saved: "저장한 행사", mine: "내 글",
  review: "검토 대기", login: "로그인", register: "회원가입", editor: "행사 등록"
};
const dateFormat = new Intl.DateTimeFormat("ko-KR", {
  timeZone: "Asia/Seoul", year: "numeric", month: "2-digit", day: "2-digit", weekday: "short"
});
let session;
let page;
let renderNumber = 0;
let noticeTimer;
let filter = "";
let keyword = "";
let order = "recent";

async function api(path, options = {}) {
  const { method = "GET", body, form } = options;
  const headers = {};
  if (method !== "GET") headers["X-CSRF-TOKEN"] = session.csrf;
  if (body) headers["Content-Type"] = "application/json";
  const response = await fetch(path, { method, headers, body: body ? JSON.stringify(body) : form });
  if (response.status === 204) return;
  const result = await response.json();
  if (!response.ok) {
    if (response.status === 403 || response.status === 401) {
      session = await api("/api/session");
      menus();
    }
    throw new Error(result.message || "요청을 처리하지 못했습니다.");
  }
  return result.data;
}

function node(tag, text, className) {
  const element = document.createElement(tag);
  if (text !== undefined) element.textContent = text;
  if (className) element.className = className;
  return element;
}

function icon(name) {
  const glyph = node("i", undefined, "icon icon-" + name);
  glyph.setAttribute("aria-hidden", "true");
  return glyph;
}

function button(label, action, className = "btn", glyph) {
  const control = node("button", label, className);
  control.type = "button";
  if (glyph) control.prepend(icon(glyph));
  control.addEventListener("click", () => run(control, action));
  return control;
}

function link(label, target, className, glyph) {
  const anchor = node("a", label, className);
  anchor.href = "#" + target;
  if (glyph) anchor.prepend(icon(glyph));
  return anchor;
}

function message(text, error = false) {
  clearTimeout(noticeTimer);
  notice.textContent = text;
  notice.classList.toggle("error", error);
  notice.hidden = !text;
  noticeTimer = setTimeout(() => { notice.hidden = true; }, error ? 6000 : 3200);
}

async function run(control, action) {
  control.disabled = true;
  try {
    await action();
  } catch (error) {
    message(error.message, true);
  } finally {
    control.disabled = false;
  }
}

function menus() {
  navigation.replaceChildren();
  account.replaceChildren();
  const tabs = ["public", "saved"];
  if (session.username) tabs.push(session.admin ? "review" : "mine");
  for (const target of tabs) {
    const tab = link(pages[target], target);
    if (target === page) tab.setAttribute("aria-current", "page");
    navigation.append(tab);
  }
  if (session.username) {
    account.append(node("span", session.admin ? "운영자" : session.username, "username"),
      button("로그아웃", async () => {
        await api("/api/logout", { method: "POST" });
        session = await api("/api/session");
        if (page === "public") await render();
        else location.hash = "public";
        message("로그아웃했습니다.");
      }, "btn light"));
  } else {
    account.append(link("로그인", "login", "btn plain"), link("회원가입", "register", "btn primary"));
  }
  promote.href = session.admin ? "#review" : "#editor";
  promote.replaceChildren(icon(session.admin ? "check" : "plus"), session.admin ? "검토할 행사 보기" : "행사 등록하기");
}

function savedKey(post) {
  return "campusmoa:saved:" + (session.username || "guest") + ":" + post.id;
}

function bookmark(post, onRemove) {
  const key = savedKey(post);
  const control = button("", () => {
    const saved = localStorage.getItem(key);
    if (saved) localStorage.removeItem(key);
    else localStorage.setItem(key, "1");
    update();
    message(saved ? "저장 목록에서 삭제했습니다." : "이 브라우저에 행사를 저장했습니다.");
    if (saved && onRemove) onRemove();
  }, "round bookmark");
  function update() {
    const saved = !!localStorage.getItem(key);
    control.setAttribute("aria-pressed", String(saved));
    control.setAttribute("aria-label", post.title + (saved ? " 저장 취소" : " 저장"));
    control.replaceChildren(icon(saved ? "bookmark-check" : "bookmark"));
  }
  update();
  return control;
}

function cover(post) {
  const img = node("img");
  img.alt = "";
  img.src = "/assets/" + (post.category || "WORKSHOP").toLowerCase() + ".webp";
  return img;
}

function metadata(post) {
  const group = node("div", undefined, "meta");
  const date = node("div");
  if (post.startsAt) {
    date.append(icon("calendar-days"), dateFormat.format(new Date(post.startsAt + "+09:00")),
      " " + post.startsAt.slice(11, 16));
  } else {
    date.append(icon("calendar-days"), "일시 미정");
  }
  const location = node("div");
  location.append(icon("map-pin"), node("span", post.venue || "장소 미정"));
  group.append(date, location);
  return group;
}

function badges(post) {
  const line = node("div", undefined, "tags");
  line.append(node("span", categories[post.category]?.[0] || "기타", "tag " + post.category));
  if (page === "mine" || page === "review") line.append(node("span", states[post.state], "tag " + post.state));
  if (post.content.startsWith("[시연 예시]")) line.append(node("span", "시연 예시", "sample"));
  return line;
}

function showDetail(post) {
  const picture = node("div", undefined, "preview");
  const close = button("", () => detail.close(), "round", "x");
  close.setAttribute("aria-label", "닫기");
  picture.append(cover(post), close);
  const info = node("div", undefined, "detail-body");
  const title = node("h2", post.title);
  title.id = "detail-title";
  info.append(badges(post), title, metadata(post));
  if (page === "review") info.append(node("p", "작성자 " + post.author, "description"));
  info.append(node("p", post.content, "copy"));
  if (page === "mine" || page === "review") info.append(actionsFor(post));
  detail.replaceChildren(picture, info);
  detail.showModal();
  detail.scrollTop = 0;
}

function actionsFor(post) {
  const row = node("div", undefined, "actions");
  function change(label, path, success, primary = false) {
    return button(label, async () => {
      const deleting = label === "삭제";
      if (deleting && !confirm("이 글을 삭제할까요?")) return;
      try {
        await api(path, { method: deleting ? "DELETE" : "POST" });
      } finally {
        detail.close();
      }
      await render(false);
      message(success);
    }, primary ? "btn primary" : "btn light");
  }
  if (page === "review") {
    row.append(change("반려", "/api/manage/posts/" + post.id + "/reject", "글을 반려했습니다."),
      change("승인 및 공개", "/api/manage/posts/" + post.id + "/approve", "행사가 공개되었습니다.", true));
  } else if (["DRAFT", "REJECTED"].includes(post.state)) {
    row.append(change("삭제", "/api/posts/" + post.id, "글을 삭제했습니다."),
      link("수정", "editor/" + post.id, "btn light"),
      change("검토 요청", "/api/posts/" + post.id + "/submit", "검토를 요청했습니다.", true));
  }
  return row;
}

function postCard(post, refresh) {
  const card = node("article", undefined, "card");
  const picture = node("div", undefined, "picture");
  picture.append(cover(post));
  if (post.state === "PUBLISHED") picture.append(bookmark(post, page === "saved" ? refresh : null));
  const info = node("div", undefined, "info");
  const heading = node("h3");
  heading.append(button(post.title, () => showDetail(post), "open"));
  info.append(badges(post), heading, metadata(post));
  if (page === "review") info.append(node("p", "작성자 " + post.author, "description"));
  card.append(picture, info);
  if (page === "mine" && post.state !== "PENDING" && post.state !== "PUBLISHED") card.append(actionsFor(post));
  if (page === "review") card.append(button("내용 검토하기", () => showDetail(post), "btn light review"));
  return card;
}

function list(posts) {
  const personal = page === "mine" || page === "review";
  const toolbar = node("div", undefined, "toolbar");
  const title = node("h2", pages[page]);
  const count = node("span");
  title.append(count);
  toolbar.append(title);
  const tools = node("div", undefined, "row tools");
  const search = node("label", undefined, "search");
  const input = node("input");
  input.type = "search";
  input.placeholder = "행사명, 장소 검색";
  input.setAttribute("aria-label", "행사 검색");
  input.value = keyword;
  input.addEventListener("input", () => { keyword = input.value; refresh(); });
  search.append(icon("search"), input);
  const sort = node("label", undefined, "sort");
  const select = node("select");
  select.setAttribute("aria-label", "정렬");
  select.add(new Option("최신순", "recent"));
  select.add(new Option("행사일순", "date"));
  select.value = order;
  select.onchange = () => { order = select.value; refresh(); };
  sort.append(select, icon("chevron-down"));
  tools.append(search, sort);
  if (page === "mine") tools.append(link("글 작성", "editor", "btn primary", "plus"));
  toolbar.append(tools);
  const filters = node("div", undefined, "filters");
  const grid = node("div", undefined, "grid");
  const choices = { "": ["전체", "layout-grid"], ...categories };
  if (page === "mine") {
    filters.append(button("전체", () => pick(""), "chip"));
    for (const [value, label] of Object.entries(states)) {
      filters.append(button(label, () => pick(value), "chip"));
    }
  } else if (!personal) {
    for (const [value, [label, glyph]] of Object.entries(choices)) {
      filters.append(button(label, () => pick(value), "chip", glyph));
    }
  }
  function pick(value) {
    filter = value;
    refresh();
  }
  function refresh() {
    const options = page === "mine" ? ["", ...Object.keys(states)] : Object.keys(choices);
    Array.from(filters.children).forEach((chip, index) => {
      chip.setAttribute("aria-pressed", String(options[index] === filter));
    });
    const term = keyword.trim().toLowerCase();
    const results = posts.filter(post => {
      if (page === "saved" && !localStorage.getItem(savedKey(post))) return false;
      if (filter && filter !== (page === "mine" ? post.state : post.category)) return false;
      return [post.title, post.venue, post.content].some(value => value?.toLowerCase().includes(term));
    });
    if (order === "date") results.sort((a, b) => (a.startsAt || "z").localeCompare(b.startsAt || "z"));
    else results.sort((a, b) => b.id - a.id);
    count.textContent = String(results.length);
    grid.replaceChildren(...results.map(post => postCard(post, refresh)));
    if (!results.length) {
      const empty = node("div", undefined, "empty");
      const fallback = { public: "아직 공개된 행사가 없어요.", mine: "아직 작성한 글이 없어요.",
        review: "검토할 행사가 없어요.", saved: "이 브라우저에 저장한 행사가 없어요." };
      empty.append(icon("inbox"), node("h3", term || filter ? "조건에 맞는 행사가 없어요." : fallback[page]));
      if (term || filter) {
        empty.append(button("필터 초기화", () => { input.value = keyword = ""; pick(""); }, "btn light"));
      } else if (page === "saved") empty.append(link("행사 둘러보기", "public", "btn light"));
      grid.append(empty);
    }
  }
  view.append(toolbar);
  if (filters.childElementCount) view.append(filters);
  view.append(grid);
  refresh();
}

function field(label, name, attributes, tag = "input") {
  const wrapper = node("label", label, "field");
  const entry = node(tag);
  Object.assign(entry, { name, ...attributes });
  wrapper.append(entry);
  return wrapper;
}

function panel(heading, description, submitText, onSubmit) {
  const form = node("form", undefined, "panel");
  form.append(node("h2", heading), node("p", description, "description"));
  const submit = node("button", submitText, "btn primary submit");
  submit.type = "submit";
  form.addEventListener("submit", event => {
    event.preventDefault();
    run(submit, () => onSubmit(new FormData(form)));
  });
  return { form, submit };
}

function loginForm(redirect) {
  const register = page === "register";
  const next = redirect ? "/editor" : "";
  const { form, submit } = panel(register ? "학생 회원가입" : "로그인",
    register ? "아이디는 영문, 숫자, 밑줄로 3~30자를 입력하세요." :
    redirect ? "행사를 등록하려면 먼저 로그인하세요." : "학생과 운영자 모두 여기에서 로그인하세요.",
    register ? "가입하기" : "로그인", async data => {
      if (register) {
        await api("/api/register", { method: "POST", body: Object.fromEntries(data) });
        location.hash = "login" + next;
        message("가입했습니다. 새 계정으로 로그인하세요.");
        return;
      }
      await api("/api/login", { method: "POST", form: new URLSearchParams(data) });
      session = await api("/api/session");
      location.hash = session.admin ? "review" : redirect ? "editor" : "public";
    });
  form.classList.add("auth");
  const username = field("아이디", "username", { required: true, autocomplete: "username",
    maxLength: 30, minLength: 3, pattern: "[A-Za-z0-9_]{3,30}", placeholder: "아이디 입력" });
  const password = field("비밀번호", "password", { type: "password", required: true,
    placeholder: register ? "8자 이상 입력" : "비밀번호 입력", maxLength: 72, minLength: register ? 8 : 1,
    autocomplete: register ? "new-password" : "current-password" });
  form.append(username, password, submit,
    link(register ? "이미 계정이 있어요 · 로그인" : "처음이신가요? 학생 회원가입",
      (register ? "login" : "register") + next, "alternate"));
  return form;
}

function editor(post) {
  const { form, submit } = panel(post ? "행사 수정" : "행사 등록",
    "저장 후 내 글에서 검토를 요청하세요. 운영자가 승인하면 공개됩니다.",
    post ? "수정 저장" : "초안 저장", async data => {
      const body = Object.fromEntries(data);
      body.startsAt = body.startsAt || null;
      body.category = body.category || null;
      await api(post ? "/api/posts/" + post.id : "/api/posts", {
        method: post ? "PUT" : "POST", body
      });
      location.hash = "mine";
      message(post ? "수정했습니다." : "초안을 저장했습니다. 검토를 요청해 주세요.");
    });
  const title = field("행사명", "title", { required: true, maxLength: 100, value: post?.title || "",
    placeholder: "행사 제목을 입력하세요" });
  const category = field("분류", "category", {}, "select");
  const select = category.lastElementChild;
  select.add(new Option("기타", ""));
  for (const [name, [label]] of Object.entries(categories)) select.add(new Option(label, name));
  select.value = post?.category || "";
  const time = field("행사 일시 (한국 시간)", "startsAt", { type: "datetime-local",
    value: post?.startsAt?.slice(0, 16) || "" });
  const venue = field("장소", "venue", { maxLength: 100, placeholder: "건물과 강의실 또는 온라인", value: post?.venue || "" });
  const fields = node("div", undefined, "fields");
  fields.append(category, time);
  const content = field("행사 소개", "content", { required: true, maxLength: 3000,
    placeholder: "참여 대상, 신청 방법, 세부 일정 등을 알려주세요.", value: post?.content || "" }, "textarea");
  const row = node("div", undefined, "actions");
  row.append(link("취소", "mine", "btn light"), submit);
  form.append(title, fields, venue, content, row);
  return form;
}

async function render(scroll = true) {
  const current = ++renderNumber;
  const [target, id] = location.hash.slice(1).split("/");
  const next = Object.hasOwn(pages, target) ? target : "public";
  if (next === "editor" && !session.username) {
    location.replace("#login/editor");
    return;
  }
  if ((next === "review" && !session.admin)
      || (["mine", "editor"].includes(next) && (!session.username || session.admin))
      || (["login", "register"].includes(next) && session.username)) {
    location.replace("#public");
    return;
  }
  if (next !== page) {
    filter = "";
    keyword = "";
    order = "recent";
  }
  page = next;
  detail.close();
  if (scroll) window.scrollTo(0, 0);
  document.title = pages[page] + " · 캠퍼스모아";
  menus();
  hero.hidden = page !== "public";
  view.setAttribute("aria-busy", "true");
  view.replaceChildren();
  try {
    if (page === "login" || page === "register") {
      view.append(loginForm(id === "editor"));
    } else if (page === "editor") {
      const post = id ? await api("/api/mine/" + encodeURIComponent(id)) : null;
      if (current !== renderNumber) return;
      if (post && !["DRAFT", "REJECTED"].includes(post.state)) throw new Error("이미 검토를 요청한 글입니다.");
      view.append(editor(post));
    } else {
      const path = page === "mine" ? "/api/mine" : page === "review" ? "/api/manage/posts" : "/api/posts";
      const posts = await api(path);
      if (current === renderNumber) list(posts);
    }
  } catch (error) {
    if (current !== renderNumber) return;
    view.append(node("p", error.message, "description"), button("다시 시도", () => render(), "btn light"));
  } finally {
    if (current === renderNumber) view.setAttribute("aria-busy", "false");
  }
}

detail.addEventListener("click", event => {
  if (event.target === detail) detail.close();
});
async function start() {
  session = await api("/api/session");
  window.addEventListener("hashchange", () => render());
  await render();
}

start().catch(() => {
  view.setAttribute("aria-busy", "false");
  view.append(node("p", "서버에 연결할 수 없습니다."), button("다시 시도", () => location.reload()));
});
