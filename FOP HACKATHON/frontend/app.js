let selectedLine = null;   // which line number the player clicked
let answered = false;      // true after a snippet has been reviewed (until Next is pressed)

const LABELS = { STRING: "String comparison", TYPE: "Type mismatch", LOGIC: "Logic", SYNTAX: "Syntax" };

function el(id) { return document.getElementById(id); }

// Asks the Java server. Never throws: returns { ok, data } even if the server is down.
async function api(url, options) {
  try {
    const res = await fetch(url, options);
    let data;
    try { data = await res.json(); } catch (e) { data = { error: "The server sent an unreadable reply." }; }
    return { ok: res.ok, data: data };
  } catch (e) {
    return { ok: false, data: { error: "Cannot reach the server. Is the Java server running?" } };
  }
}

function formBody(fields) {
  return Object.keys(fields)
    .map(k => k + "=" + encodeURIComponent(fields[k]))
    .join("&");
}

function postForm(url, fields) {
  return api(url, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: formBody(fields)
  });
}

async function loadNext() {
  // the AI may take a few seconds to write a new program
  el("bubble").textContent = "🦑 Sotong is writing a new program...";
  el("source").style.display = "none";
  el("nextBtn").style.display = "none";
  el("submitBtn").disabled = true;
  el("code").innerHTML = "";
  const r = await api("/api/next");
  if (!r.ok) {                          // e.g. empty or corrupted question file
    el("bubble").textContent = "🦑 Oops: " + r.data.error;
    el("code").innerHTML = "";
    el("submitBtn").disabled = true;
    return;
  }
  const data = r.data;

  el("bubble").textContent = "🦑 " + data.intro;
  const badge = el("source");
  badge.style.display = "inline-block";
  badge.className = "badge " + (data.aiGenerated ? "ai" : "stored");
  badge.textContent = data.aiGenerated ? "✨ New program written by AI" : "📚 Stored program";
  el("explanation").value = "";
  el("result").innerHTML = "";
  el("error").textContent = "";
  el("aiMode").textContent = "";
  el("nextBtn").style.display = "none";
  el("submitBtn").disabled = false;
  selectedLine = null;
  answered = false;

  const box = el("code");
  box.innerHTML = "";
  box.classList.remove("locked");
  data.lines.forEach((text, i) => {
    const div = document.createElement("div");
    div.className = "line";
    div.textContent = (i + 1) + "   " + text;
    div.onclick = () => selectLine(i + 1, div);
    box.appendChild(div);
  });
}

function selectLine(number, div) {
  if (answered) return;                 // the answer is already shown, lines are locked
  selectedLine = number;
  document.querySelectorAll(".line").forEach(d => d.classList.remove("selected"));
  div.classList.add("selected");
}

function addPara(parent, text, bold) {
  const p = document.createElement("p");
  if (bold) {
    const b = document.createElement("b");
    b.textContent = text;
    p.appendChild(b);
  } else {
    p.textContent = text;
  }
  parent.appendChild(p);
  return p;
}

async function submitAnswer() {
  if (answered) return;
  el("error").textContent = "";
  el("submitBtn").disabled = true;
  el("result").textContent = "🦑 Sotong is thinking...";   // the AI can take a few seconds

  const r = await postForm("/api/submit", {
    line: selectedLine === null ? "" : selectedLine,
    explanation: el("explanation").value
  });

  el("result").textContent = "";
  if (!r.ok) {                          // custom exception message or network problem
    el("error").textContent = r.data.error;
    el("submitBtn").disabled = false;
    return;
  }
  const data = r.data;
  answered = true;

  // colour the lines: green for the real bug, red if the player picked a wrong one
  const lines = document.querySelectorAll(".line");
  lines.forEach(d => d.classList.remove("selected"));
  el("code").classList.add("locked");
  lines[data.correctLine - 1].classList.add("correct");
  if (selectedLine !== data.correctLine) lines[selectedLine - 1].classList.add("wrong");

  // textContent (not innerHTML), so nothing the AI writes can break the page
  const box = el("result");
  let verdict;
  if (data.passed) verdict = "Correct!";
  else if (data.lineCorrect) verdict = "Right line, but the explanation needs work.";
  else verdict = "Not quite. That is not the buggy line.";
  const v = addPara(box, verdict, true);
  v.firstChild.className = "verdict " + (data.passed ? "good" : data.lineCorrect ? "meh" : "bad");
  addPara(box, "🦑 " + data.sotongReply, false);
  const f = addPara(box, data.followUp, false);
  f.style.fontStyle = "italic";

  el("aiMode").textContent = data.aiOnline
    ? "AI online: Sotong's reply came from the AI."
    : "Offline mode: graded with the keyword check.";
  el("nextBtn").style.display = "inline";
  loadProgress();
}

async function loadProgress() {
  const r = await api("/api/progress");
  el("progress").innerHTML = r.ok ? buildBars(r.data) : "";
}

// Asks for feedback on the whole progress: a summary, the bug type to practise, and tips.
async function loadAdvice() {
  const btn = el("adviceBtn");
  btn.disabled = true;
  btn.textContent = "Sotong's senior is thinking...";
  const r = await api("/api/summary");
  btn.disabled = false;
  btn.textContent = "Get feedback on my progress";

  const box = el("advice");
  box.style.display = "block";
  if (!r.ok) {
    el("adviceSummary").textContent = r.data.error;
    el("adviceFocus").textContent = "";
    el("adviceTips").innerHTML = "";
    el("adviceMode").textContent = "";
    return;
  }
  const d = r.data;
  el("adviceSummary").textContent = d.summary;
  el("adviceFocus").textContent = d.focus ? "🎯 Practise next: " + (LABELS[d.focus] || d.focus) : "";
  const list = el("adviceTips");
  list.innerHTML = "";
  d.tips.forEach(t => {
    const li = document.createElement("li");
    li.textContent = t;                 // textContent, so nothing the AI writes can break the page
    list.appendChild(li);
  });
  el("adviceMode").textContent = d.aiOnline
    ? "AI online: this feedback was written by the AI."
    : "Offline mode: feedback written from fixed rules.";
}

// Makes one row per category with a coloured bar showing the correct percentage
const COLORS = { STRING: "#ff5c93", TYPE: "#7c5cff", LOGIC: "#19c3a6", SYNTAX: "#ffb020" };

function buildBars(data) {
  let html = "";
  data.forEach(item => {
    const pct = item.attempts === 0 ? 0 : Math.round(100 * item.correct / item.attempts);
    const name = LABELS[item.category] || item.category;
    const color = COLORS[item.category] || "#7c5cff";
    html += "<div class='row'><span class='cat'>" + name + "</span>" +
            "<span class='track'><span class='fill' style='width:" + pct + "%;background:" + color + "'></span></span>" +
            "<span class='pct'>" + item.correct + "/" + item.attempts + " (" + pct + "%)</span></div>";
  });
  return html;
}

loadNext();   // runs when the page opens
loadProgress();
