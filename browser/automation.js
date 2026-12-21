const { searchWeb, readWebpage } = require("./search");

function validateUrl(address) {
  const url = new URL(address);

  if (!["http:", "https:"].includes(url.protocol)) {
    throw new Error("Only HTTP and HTTPS websites are allowed.");
  }

  const host = url.hostname.toLowerCase();

  if (
    host === "localhost" ||
    host.endsWith(".localhost") ||
    host.endsWith(".local") ||
    /^(127\.|10\.|192\.168\.|169\.254\.|0\.|::1$)/.test(host) ||
    /^172\.(1[6-9]|2[0-9]|3[01])\./.test(host)
  ) {
    throw new Error("Private network addresses are not allowed.");
  }

  return url.href;
}

async function browserAction(action, value, approved = false) {
  if (!approved) {
    return {
      success: false,
      requiresApproval: true,
      message: "এই Browser Action করার আগে ব্যবহারকারীর অনুমতি প্রয়োজন।"
    };
  }

  if (action === "search") {
    const results = await searchWeb(String(value).slice(0, 200));
    return { success: true, results: results.slice(0, 5) };
  }

  if (action === "read") {
    const url = validateUrl(String(value));
    const page = await readWebpage(url);
    return { success: true, page };
  }

  if (action === "open") {
    const url = validateUrl(String(value));
    return {
      success: true,
      action: "open",
      url,
      message: "URL যাচাই হয়েছে। এখন Browser Center থেকে খুলতে হবে।"
    };
  }

  throw new Error("Unsupported browser action.");
}

module.exports = { browserAction, validateUrl };
