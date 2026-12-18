"use strict";

const view = document.querySelector("#view");
const account = document.querySelector("#account");
const navigation = document.querySelector("#navigation");
const notice = document.querySelector("#notice");
const statusNames = { DRAFT: "초안", PENDING: "검토 대기", PUBLISHED: "공개", REJECTED: "반려" };
const dates = new Intl.DateTimeFormat("ko-KR", { dateStyle: "medium", timeZone: "Asia/Seoul" });
let session;
let page = "public";
let keyword = "";
let editing;

async function api(path, options = {}) {
  const { method = "GET", body, form } = options;
  const headers = {};
  if (method !== "GET") headers["X-CSRF-TOKEN"] = session.csrf;
  if (body) headers["Content-Type"] = "application/json";
  const response = await fetch(path, { method, headers, body: body ? JSON.stringify(body) : form });
  if (response.status === 204) return;
  const result = await response.json();
  if (!response.ok) throw new Error(result.message || "요청을 처리하지 못했습니다.");
  return result.data;
}

function node(tag, text, className) {
  const element = document.createElement(tag);
  if (text !== undefined) element.textContent = text;
  if (className) element.className = className;
  return element;
}

function button(label, action, primary = false) {
  const element = node("button", label, primary ? "primary" : "");
  element.type = "button";
  if (action) element.addEventListener("click", () => run(element, action));
  return element;
}

function message(text, error = false) {
  notice.textContent = text;
  notice.classList.toggle("error", error);
  notice.hidden = !text;
}

async function run(control, action) {
  control.disabled = true;
  message("");
  try {
    await action();
  } catch (error) {
    message(error.message, true);
  } finally {
    control.disabled = false;
  }
}

function go(target, post) {
  page = target;
  editing = post;
  return render();
}

function menus() {
  navigation.replaceChildren();
  account.replaceChildren();
  const tabs = [["public", "공개 행사"]];
  if (session.admin) tabs.push(["review", "검토 대기"]);
  else if (session.username) tabs.push(["mine", "내 글"], ["editor", "글 작성"]);
  for (const [target, label] of tabs) {
    const tab = button(label, () => go(target));
    if (target === page) tab.setAttribute("aria-current", "page");
    navigation.append(tab);
  }

  if (session.username) {
    account.append(node("span", session.admin ? "운영자" : session.username, "meta"),
      button("로그아웃", async () => {
        await api("/api/logout", { method: "POST" });
        session = await api("/api/session");
        await go("public");
        message("로그아웃했습니다.");
      }));
  } else {
    account.append(button("로그인", () => go("login")), button("회원가입", () => go("register"), true));
  }
}

function searchForm() {
  const form = node("form", undefined, "search");
  const field = node("input");
  field.type = "search";
  field.placeholder = "제목 또는 본문 검색";
  field.setAttribute("aria-label", "제목 또는 본문 검색");
  field.value = keyword;
  const submit = button("검색");
  submit.type = "submit";
  form.append(field, submit);
  form.addEventListener("submit", event => {
    event.preventDefault();
    keyword = field.value.trim();
    run(submit, render);
  });
  return form;
}

function postCard(post) {
  const card = node("article", undefined, "card");
  const meta = [dates.format(new Date(post.createdAt))];
  if (page !== "public") meta.unshift(statusNames[post.state]);
  if (page === "review") meta.push(post.author);
  card.append(node("p", meta.join(" · "), "meta"), node("h3", post.title),
    node("p", post.content, "body-copy"));

  const actions = node("div", undefined, "actions");
  const change = (label, path, success, method = "POST", primary = false) =>
    button(label, async () => {
      if (method === "DELETE" && !confirm("이 글을 삭제할까요?")) return;
      await api(path, { method });
      await render();
      message(success);
    }, primary);

  if (page === "review") {
    actions.append(
      change("승인 및 공개", "/api/manage/posts/" + post.id + "/approve", "글이 공개되었습니다.", "POST", true),
      change("반려", "/api/manage/posts/" + post.id + "/reject", "글을 반려했습니다."));
  }
  if (page === "mine" && ["DRAFT", "REJECTED"].includes(post.state)) {
    actions.append(
      change("검토 요청", "/api/posts/" + post.id + "/submit", "운영자에게 검토를 요청했습니다.", "POST", true),
      button("수정", () => go("editor", post)),
      change("삭제", "/api/posts/" + post.id, "글을 삭제했습니다.", "DELETE"));
  }
  if (actions.childElementCount) card.append(actions);
  return card;
}

function field(label, name, options = {}) {
  const wrapper = node("label", label);
  const entry = node(options.multiline ? "textarea" : "input");
  Object.assign(entry, { name, required: true, ...options.attributes });
  wrapper.append(entry);
  return wrapper;
}

function formPanel(heading, fields, label, onSubmit) {
  const form = node("form", undefined, "card editor");
  const submit = button(label, undefined, true);
  submit.type = "submit";
  const actions = node("div", undefined, "actions");
  actions.append(submit);
  form.append(node("h2", heading), ...fields, actions);
  form.addEventListener("submit", event => {
    event.preventDefault();
    run(submit, () => onSubmit(new FormData(form)));
  });
  return form;
}

function loginForm() {
  const register = page === "register";
  const username = field("아이디", "username", {
    attributes: { autocomplete: "username", maxLength: 30, minLength: 3, pattern: "[A-Za-z0-9_]{3,30}" }
  });
  const password = field("비밀번호", "password", {
    attributes: { type: "password", maxLength: 72, autocomplete: register ? "new-password" : "current-password" }
  });
  if (register) password.lastElementChild.minLength = 8;
  return formPanel(register ? "학생 회원가입" : "로그인", [username, password], register ? "가입하기" : "로그인", async data => {
    if (register) {
      await api("/api/register", { method: "POST", body: Object.fromEntries(data) });
      await go("login");
      message("가입했습니다. 새 계정으로 로그인하세요.");
      return;
    }
    await api("/api/login", { method: "POST", form: new URLSearchParams(data) });
    session = await api("/api/session");
    await go(session.admin ? "review" : "public");
  });
}

function editor() {
  const post = editing;
  const title = field("제목", "title", { attributes: { maxLength: 100, value: post?.title || "" } });
  const content = field("본문", "content", { multiline: true, attributes: { maxLength: 3000, value: post?.content || "" } });
  return formPanel(post ? "글 수정" : "행사 홍보글 작성", [title, content],
    post ? "수정 저장" : "초안 저장", async data => {
      await api(post ? "/api/posts/" + post.id : "/api/posts", {
        method: post ? "PUT" : "POST", body: Object.fromEntries(data)
      });
      await go("mine");
      message(post ? "수정했습니다." : "초안을 저장했습니다. 내 글에서 검토를 요청하세요.");
    });
}

let renderNumber = 0;

async function render() {
  const current = ++renderNumber;
  const target = page;
  menus();
  view.setAttribute("aria-busy", "true");
  view.replaceChildren();
  try {
    if (target === "login" || target === "register") {
      view.append(loginForm());
      return;
    }
    if (target === "editor") {
      view.append(editor());
      return;
    }
    const pages = {
      public: ["/api/posts?keyword=" + encodeURIComponent(keyword), "공개 행사", "표시할 공개 행사가 없습니다."],
      mine: ["/api/mine", "내 글", "아직 작성한 글이 없습니다."],
      review: ["/api/manage/posts", "검토 대기", "검토를 기다리는 글이 없습니다."]
    };
    const [path, title, empty] = pages[target];
    view.append(node("h2", title));
    if (target === "public") view.append(searchForm());
    const posts = await api(path);
    if (current !== renderNumber) return;
    if (posts.length) view.append(...posts.map(postCard));
    else view.append(node("p", empty, "card empty"));
  } finally {
    if (current === renderNumber) view.setAttribute("aria-busy", "false");
  }
}

api("/api/session").then(initial => {
  session = initial;
  return render();
}).catch(error => {
  view.setAttribute("aria-busy", "false");
  message(error.message, true);
});
