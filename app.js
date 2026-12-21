const chat = document.querySelector("#chat");
const form = document.querySelector("#composer");
const input = document.querySelector("#prompt");
const sendBtn = document.querySelector("#sendBtn");
const micBtn = document.querySelector("#micBtn");
const statusEl = document.querySelector("#status");
const controlResult = document.querySelector("#control-result");

const MEMORY_KEY = "shadow_x_ai_chat_history";
const history = (() => {
  try {
    const saved = JSON.parse(localStorage.getItem(MEMORY_KEY) || "[]");
    return Array.isArray(saved) ? saved.filter(m => m && ["user","assistant"].includes(m.role) && typeof m.content === "string").slice(-100) : [];
  } catch { return []; }
})();
function saveHistory() {
  try { localStorage.setItem(MEMORY_KEY, JSON.stringify(history.slice(-100))); }
  catch (error) { console.warn("Memory save failed:", error); }
}
function restoreHistory() {
  history.forEach(message => {
    if (message.display !== false) addMessage(message.role, message.content);
  });
}
let busy = false;

function addMessage(role, text) {
  const article = document.createElement("article");
  article.className = `message ${role}`;

  const sender = document.createElement("div");
  sender.className = "sender";
  sender.textContent = role === "user" ? "YOU" : "SHADOW X";

  const body = document.createElement("p");
  body.textContent = text;

  article.append(sender, body);
  chat.appendChild(article);
  chat.scrollTop = chat.scrollHeight;
}

function setBusy(value) {
  busy = value;
  sendBtn.disabled = value;
  statusEl.textContent = value ? "AI PROCESSING..." : "HYBRID JARVIS · ONLINE";
}

function wantsWrittenReply(message) {
  return /লিখে দাও|লিখে দেবে|লিখে দিন|লেখা দাও|লিখিত উত্তর|টেক্সট দাও|লিখে দেখাও|write it|write this|show in text|text করে দাও/i.test(message);
}

async function sendMessage(raw, options = {}) {
  const message = raw.trim();
  if (!message || busy) return;

  const showText = options.voice
    ? wantsWrittenReply(message)
    : true;

  input.value = "";
  if (showText) addMessage("user", message);
  history.push({ role: "user", content: message, display: showText });
  saveHistory();

  setBusy(true);

  try {
    const response = await fetch("/api/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ messages: history.slice(-10) })
    });

    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.error || `Server error ${response.status}`);

    const reply = typeof data.reply === "string" ? data.reply : "উত্তর পাওয়া যায়নি।";
    if (showText) addMessage("assistant", reply);
    if (autoSpeak.checked) speakText(reply);
    history.push({ role: "assistant", content: reply, display: showText });
    saveHistory();

  } catch (error) {
    addMessage("assistant", `Connection error: ${error.message}`);
  } finally {
    setBusy(false);
    input.focus();
  }
}

async function runControl(action, button) {
  if (button.disabled) return;

  button.disabled = true;
  controlResult.textContent = "PROCESSING...";

  try {
    const response = await fetch("/api/control", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ action })
    });

    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.error || "Control failed");

    if (action === "battery" && data.data) {
      const b = data.data;
      controlResult.textContent =
        `BATTERY: ${b.percentage}%\n` +
        `TEMPERATURE: ${b.temperature}°C\n` +
        `STATUS: ${b.status}\n` +
        `HEALTH: ${b.health}`;
    } else {
      controlResult.textContent = data.message || "ACTION COMPLETED";
    }

  } catch (error) {
    controlResult.textContent = `ERROR: ${error.message}`;
  } finally {
    button.disabled = false;
  }
}

document.querySelectorAll(".dash-card").forEach(button => {
  button.addEventListener("click", () => {
    runControl(button.dataset.action, button);
  });
});

restoreHistory();

form.addEventListener("submit", event => {
  event.preventDefault();
  sendMessage(input.value);
});

input.addEventListener("keydown", event => {
  if (event.key === "Enter" && !event.shiftKey) {
    event.preventDefault();
    form.requestSubmit();
  }
});

document.querySelectorAll(".quick").forEach(button => {
  button.addEventListener("click", () => {
    sendMessage(button.dataset.prompt || "");
  });
});

const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;

if (SpeechRecognition) {
  const recognition = new SpeechRecognition();
  recognition.lang = "bn-BD";
  recognition.interimResults = false;
  recognition.maxAlternatives = 1;

  micBtn.addEventListener("click", () => {
    try {
      recognition.start();
      statusEl.textContent = "LISTENING...";
    } catch {
      statusEl.textContent = "MICROPHONE BUSY";
    }
  });

  recognition.onresult = event => {
    const spokenText = event.results[0][0].transcript.trim();
    if (!spokenText) return;

    input.value = "";
    statusEl.textContent = "VOICE COMMAND RECEIVED...";
    sendMessage(spokenText, { voice: true });
  };

  recognition.onerror = () => {
    statusEl.textContent = "VOICE INPUT ERROR";
  };

  recognition.onend = () => {
    if (!busy) statusEl.textContent = "HYBRID JARVIS · ONLINE";
  };
} else {
  micBtn.disabled = true;
  micBtn.title = "Speech Recognition not supported";
}

const voiceSelect = document.querySelector("#voiceSelect");
const voiceLanguage = document.querySelector("#voiceLanguage");
const voiceRate = document.querySelector("#voiceRate");
const voiceTestBtn = document.querySelector("#voiceTestBtn");
const stopVoiceBtn = document.querySelector("#stopVoiceBtn");
const autoSpeak = document.querySelector("#autoSpeak");
const voiceInfo = document.querySelector("#voiceInfo");

let availableVoices = [];

function loadVoices() {
  if (!("speechSynthesis" in window)) {
    voiceInfo.textContent = "Text-to-speech is not supported.";
    voiceTestBtn.disabled = true;
    stopVoiceBtn.disabled = true;
    return;
  }

  availableVoices = speechSynthesis.getVoices();
  const old = voiceSelect.value;

  voiceSelect.innerHTML = '<option value="">Default voice</option>';

  availableVoices.forEach((voice) => {
    const option = document.createElement("option");
    option.value = voice.name;
    option.textContent = `${voice.name} (${voice.lang})`;
    voiceSelect.appendChild(option);
  });

  if (availableVoices.some(v => v.name === old)) {
    voiceSelect.value = old;
  }

  voiceInfo.textContent = availableVoices.length
    ? `${availableVoices.length} phone voices available.`
    : "No voices loaded. Check Android Text-to-speech settings.";
}

function speakText(text) {
  if (!("speechSynthesis" in window)) return;

  speechSynthesis.cancel();

  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = voiceLanguage.value || "bn-BD";

  const selected = availableVoices.find(
    voice => voice.name === voiceSelect.value
  );

  if (selected) utterance.voice = selected;

  utterance.rate = Number(voiceRate.value || 1);

  utterance.onstart = () => {
    statusEl.textContent = "SPEAKING...";
  };

  utterance.onend = () => {
    if (!busy) statusEl.textContent = "HYBRID JARVIS · ONLINE";
  };

  utterance.onerror = () => {
    statusEl.textContent = "VOICE PLAYBACK ERROR";
  };

  speechSynthesis.speak(utterance);
}

if ("speechSynthesis" in window) {
  speechSynthesis.onvoiceschanged = loadVoices;
  loadVoices();
}

voiceTestBtn.addEventListener("click", () => {
  const sample = voiceLanguage.value === "bn-BD"
    ? "স্বাগতম। আমি শ্যাডো এক্স এ আই।"
    : "Hello. I am Shadow X AI.";

  speakText(sample);
});

stopVoiceBtn.addEventListener("click", () => {
  if ("speechSynthesis" in window) speechSynthesis.cancel();
  statusEl.textContent = "VOICE STOPPED";
});

voiceLanguage.addEventListener("change", () => {
  loadVoices();
});


// SHADOW X BROWSER NAVIGATION
const browserForm = document.querySelector("#browser-form");
const browserUrl = document.querySelector("#browser-url");
const browserStatus = document.querySelector("#browser-status");
const approvalPanel = document.querySelector("#browser-approval");
const approvalMessage = document.querySelector("#browser-approval-message");
const approveButton = document.querySelector("#browser-approve");
const cancelButton = document.querySelector("#browser-cancel");

let pendingBrowserUrl = "";
let pendingApprovalToken = "";

browserForm.addEventListener("submit", async event => {
  event.preventDefault();

  try {
    const address = new URL(browserUrl.value.trim());
    if (!["http:", "https:"].includes(address.protocol)) {
      throw new Error("Only HTTP and HTTPS websites are allowed.");
    }

    pendingBrowserUrl = address.href;
    pendingApprovalToken = "";

    const response = await fetch("/api/browser", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        action: "open",
        value: pendingBrowserUrl
      })
    });

    const result = await response.json();
    if (!response.ok || !result.requiresApproval || !result.token) {
      throw new Error(result.error || "Approval token request failed.");
    }

    pendingApprovalToken = result.token;
    approvalMessage.textContent =
      "এই ওয়েবসাইটটি খুলতে অনুমতি দেবে? " + pendingBrowserUrl +
      " (২ মিনিটের মধ্যে অনুমোদন করতে হবে)";
    approvalPanel.hidden = false;
    browserStatus.textContent = "Waiting for your approval.";
  } catch (error) {
    browserStatus.textContent = "Error: " + error.message;
  }
});

approveButton.addEventListener("click", async () => {
  if (!pendingBrowserUrl || !pendingApprovalToken) return;

  const target = pendingBrowserUrl;
  const token = pendingApprovalToken;
  pendingBrowserUrl = "";
  pendingApprovalToken = "";
  approvalPanel.hidden = true;

  const newTab = window.open("about:blank", "_blank");
  if (!newTab) {
    browserStatus.textContent = "Browser blocked the new tab. Allow pop-ups and try again.";
    return;
  }

  try {
    const response = await fetch("/api/browser", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        action: "open",
        value: target,
        token
      })
    });

    const result = await response.json();
    if (!response.ok || !result.success) {
      throw new Error(result.error || "Browser action failed.");
    }

    newTab.location.href = result.url;
    browserStatus.textContent = "Website opened: " + result.url;
  } catch (error) {
    newTab.close();
    browserStatus.textContent = "Error: " + error.message;
  }
});

cancelButton.addEventListener("click", () => {
  pendingBrowserUrl = "";
  pendingApprovalToken = "";
  approvalPanel.hidden = true;
  browserStatus.textContent = "Browser action cancelled.";
});
