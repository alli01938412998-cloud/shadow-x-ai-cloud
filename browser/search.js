function decodeResultUrl(value) {
  const cleaned = value.replace(/&amp;/g, "&");
  try {
    const parsed = new URL(cleaned, "https://duckduckgo.com");
    const target = parsed.searchParams.get("uddg");
    return target || parsed.href;
  } catch {
    return cleaned;
  }
}

const https = require("https");
const http = require("http");

function searchWeb(query) {
  return new Promise((resolve, reject) => {
    if (!query || typeof query !== "string") {
      return reject(new Error("Search query is required"));
    }

    const url = new URL("https://html.duckduckgo.com/html/");
    url.searchParams.set("q", query);

    https.get(url, {
      headers: {
        "User-Agent": "Mozilla/5.0 SHADOW-X-AI/0.3"
      },
      timeout: 15000
    }, (res) => {
      let html = "";

      res.on("data", chunk => html += chunk);
      res.on("end", () => {
        const results = [];
        const regex = /class="result__a" href="([^"]+)"[^>]*>(.*?)<\/a>/gs;

        for (const match of html.matchAll(regex)) {
          results.push({
            url: decodeResultUrl(match[1]),
            title: match[2].replace(/<[^>]*>/g, "").trim()
          });
          if (results.length >= 8) break;
        }

        resolve(results);
      });
    }).on("error", reject);
  });
}

module.exports = { searchWeb };

function readWebpage(address) {
  return new Promise((resolve, reject) => {
    let url;

    try {
      url = new URL(address);
      if (!["http:", "https:"].includes(url.protocol)) {
        throw new Error("Only HTTP/HTTPS websites are allowed");
      }

      const host = url.hostname.toLowerCase();
      if (
        host === "localhost" ||
        host.endsWith(".localhost") ||
        host.endsWith(".local") ||
        host === "metadata.google.internal" ||
        /^(127\.|10\.|192\.168\.|169\.254\.|0\.|::1$)/.test(host) ||
        /^172\.(1[6-9]|2[0-9]|3[01])\./.test(host)
      ) {
        throw new Error("Private network addresses are not allowed");
      }
    } catch (error) {
      return reject(error);
    }

    const client = url.protocol === "https:" ? https : http;

    const request = client.get(url, {
      headers: {
        "User-Agent": "Mozilla/5.0 SHADOW-X-AI/0.3",
        "Accept": "text/html,text/plain"
      },
      timeout: 15000
    }, (res) => {
      if (res.statusCode >= 300 && res.statusCode < 400) {
        res.resume();
        return reject(new Error("Redirects are not supported yet"));
      }

      if (res.statusCode !== 200) {
        res.resume();
        return reject(new Error("Website returned status " + res.statusCode));
      }

      const type = String(res.headers["content-type"] || "");
      if (!/text\/html|text\/plain/i.test(type)) {
        res.resume();
        return reject(new Error("This page is not HTML or plain text"));
      }

      let html = "";
      let size = 0;
      const maxSize = 1024 * 1024;

      res.on("data", chunk => {
        size += chunk.length;
        if (size > maxSize) {
          request.destroy(new Error("Webpage is too large"));
          return;
        }
        html += chunk.toString("utf8");
      });

      res.on("end", () => {
        const title = (html.match(/<title[^>]*>([\s\S]*?)<\/title>/i) || [,""])[1]
          .replace(/<[^>]*>/g, "")
          .replace(/\s+/g, " ")
          .trim();

        const content = html
          .replace(/<script[\s\S]*?<\/script>/gi, " ")
          .replace(/<style[\s\S]*?<\/style>/gi, " ")
          .replace(/<[^>]+>/g, " ")
          .replace(/&nbsp;/gi, " ")
          .replace(/&amp;/gi, "&")
          .replace(/&quot;/gi, '"')
          .replace(/&#39;/gi, "'")
          .replace(/\s+/g, " ")
          .trim()
          .slice(0, 12000);

        resolve({ url: url.href, title, content });
      });
    });

    request.on("timeout", () => request.destroy(new Error("Website request timed out")));
    request.on("error", reject);
  });
}

module.exports = { searchWeb, readWebpage };
