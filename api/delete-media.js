// Vercel Serverless Function: /api/delete-media.js
// Keeps Cloudinary API Secret 100% safe on the server (never inside the Android APK!).
// Required Vercel Environment Variables:
//   CLOUDINARY_CLOUD_NAME = omwo2g8n
//   CLOUDINARY_API_KEY    = <your Cloudinary API Key>
//   CLOUDINARY_API_SECRET = <your Cloudinary API Secret>
//   CHAT_PUSH_SECRET      = novapulse_chat_v1_secret

import crypto from "crypto";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ ok: false, error: "Method not allowed" });
  }
  try {
    const body = typeof req.body === "string" ? JSON.parse(req.body || "{}") : (req.body || {});
    const expectedSecret = process.env.CHAT_PUSH_SECRET || "novapulse_chat_v1_secret";
    if (!body.secret || body.secret !== expectedSecret) {
      return res.status(401).json({ ok: false, error: "Unauthorized" });
    }

    const publicId = String(body.publicId || "").trim();
    const rawType = String(body.resourceType || "image").trim().toLowerCase();
    const resourceType = ["image", "video", "raw"].includes(rawType) ? rawType : "image";
    if (!publicId) {
      return res.status(400).json({ ok: false, error: "Missing publicId" });
    }

    const cloudName = String(process.env.CLOUDINARY_CLOUD_NAME || "omwo2g8n").toLowerCase();
    const apiKey = process.env.CLOUDINARY_API_KEY || "";
    const apiSecret = process.env.CLOUDINARY_API_SECRET || "";
    if (!apiKey || !apiSecret) {
      return res.status(500).json({ ok: false, error: "Cloudinary credentials not configured" });
    }

    const timestamp = Math.floor(Date.now() / 1000).toString();
    const sigBase = `invalidate=true&public_id=${publicId}&timestamp=${timestamp}${apiSecret}`;
    const signature = crypto.createHash("sha1").update(sigBase).digest("hex");

    const params = new URLSearchParams({
      public_id: publicId,
      timestamp,
      invalidate: "true",
      api_key: apiKey,
      signature
    });

    const url = `https://api.cloudinary.com/v1_1/${cloudName}/${resourceType}/destroy`;
    const r = await fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: params.toString()
    });
    const out = await r.json().catch(() => ({}));
    return res.status(r.ok ? 200 : 502).json({ ok: r.ok, result: out });
  } catch (err) {
    return res.status(500).json({ ok: false, error: String(err?.message || err) });
  }
}
