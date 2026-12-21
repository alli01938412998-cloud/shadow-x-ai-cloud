SHADOW X AI — Prototype 0.2
============================

এই ফোল্ডারে যা আছে:
- index.html: অ্যাপের পেজ
- style.css: ডিজাইন
- app.js: চ্যাট ও ভয়েস ইনপুট
- server.js: Node.js backend; AI provider-এ নিরাপদ API request
- manifest.json: PWA পরিচিতি
- .env.example: server environment variable-এর নমুনা

চালানোর জন্য:
1) Node.js 18 বা তার পরের সংস্করণ ইনস্টল থাকা সার্ভার/হোস্ট দরকার।
2) এই ফোল্ডারে terminal খুলে: npm নেই, তাই সরাসরি চালাও: node server.js
3) Server environment-এ AI_API_KEY, AI_BASE_URL, AI_MODEL সেট করো।
4) তারপর browser-এ http://localhost:3000 খোলো।

গুরুত্বপূর্ণ:
- API key কখনো index.html, app.js বা অন্য frontend ফাইলে লিখবে না।
- শুধু Acode preview দিয়ে backend চালু হবে না।
- AI provider-এর API key/usage-এর জন্য আলাদা অ্যাকাউন্ট ও খরচ লাগতে পারে।
- এই prototype নিজে থেকে কোনো API key তৈরি করে না।
- Voice recognition ব্রাউজার/ডিভাইস সমর্থনের ওপর নির্ভর করে।
- বর্তমান সংস্করণে voice input আছে; voice output এখনো যোগ করা হয়নি।
