// Place this file at: api/chat-push.js inside your Vercel repo (next to index.html — do NOT edit index.html!)
// Required Vercel Environment Variables (Settings -> Environment Variables -> Redeploy):
//   ONESIGNAL_APP_ID    = 4f232aa6-5657-4840-8ca4-1f090e68a73d
//   ONESIGNAL_REST_KEY  = <Your OneSignal REST / App API Key>
//   CHAT_PUSH_SECRET    = novapulse_chat_v1_secret   (optional; matches app default)

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");

  if (req.method === "OPTIONS") {
    return res.status(200).end();
  }
  if (req.method !== "POST") {
    return res.status(405).json({ ok: false, error: "Method not allowed" });
  }

  try {
    const body = typeof req.body === "string" ? JSON.parse(req.body) : (req.body || {});
    const expectedSecret = process.env.CHAT_PUSH_SECRET || "novapulse_chat_v1_secret";
    if (!body.secret || body.secret !== expectedSecret) {
      return res.status(401).json({ ok: false, error: "Unauthorized" });
    }

    const appId = (process.env.ONESIGNAL_APP_ID || "4f232aa6-5657-4840-8ca4-1f090e68a73d").trim();
    const restKey = (process.env.ONESIGNAL_REST_KEY || "").trim();
    if (!restKey) {
      return res.status(500).json({ ok: false, error: "Missing ONESIGNAL_REST_KEY env var on Vercel" });
    }

    const targetAuthUid = String(body.targetAuthUid || "").trim();
    const targetFzUid = String(body.targetFzUid || "").trim();
    const fromUid = String(body.fromUid || "").trim();
    const fromName = String(body.fromName || "Friend").trim().slice(0, 60);
    const fromPhotoUrl = String(body.fromPhotoUrl || "").trim().slice(0, 320);
    const msgId = String(body.msgId || `m_${Date.now()}`).trim();
    const text = String(body.text || "").trim().slice(0, 500);
    const songTitle = String(body.songTitle || "").trim().slice(0, 120);
    const songArtist = String(body.songArtist || "").trim().slice(0, 120);
    const songId = String(body.songId || "").trim().slice(0, 80);
    const songArtUrl = String(body.songArtUrl || "").trim().slice(0, 320);
    const songStreamUrl = String(body.songStreamUrl || "").trim().slice(0, 360);
    const tsMs = Number(body.tsMs || Date.now());
    const isAiReply = Boolean(body.isAiReply);

    if (!targetAuthUid && !targetFzUid) {
      return res.status(400).json({ ok: false, error: "Missing target user ID" });
    }

    const previewText = text
      ? text
      : (songTitle ? `Shared a song: ${songTitle}${songArtist ? ` — ${songArtist}` : ""}` : "New message");

    const authHeader =
      /^key\s+/i.test(restKey) || /^basic\s+/i.test(restKey)
        ? restKey
        : (restKey.startsWith("os_v2_") ? `Key ${restKey}` : `Basic ${restKey}`);

    const payload = {
      app_id: appId,
      target_channel: "push",
      headings: { en: isAiReply ? `Nova AI • ${fromName}` : fromName },
      contents: { en: previewText },
      android_group: `nova_chat_${fromUid || "friend"}`,
      collapse_id: `chat_${fromUid || "friend"}`,
      priority: 10,
      ttl: 86400,
      data: {
        type: "nova_chat_msg",
        fromUid,
        fromName,
        fromPhotoUrl,
        msgId,
        text,
        songId,
        songTitle,
        songArtist,
        songArtUrl,
        songStreamUrl,
        tsMs,
        isAiReply
      }
    };

    if (targetAuthUid) {
      payload.include_aliases = { external_id: [targetAuthUid] };
    } else {
      payload.filters = [{ field: "tag", key: "fz_uid", relation: "=", value: targetFzUid }];
    }

    const osResp = await fetch("https://api.onesignal.com/notifications", {
      method: "POST",
      headers: {
        "Content-Type": "application/json; charset=utf-8",
        "Authorization": authHeader
      },
      body: JSON.stringify(payload)
    });

    const data = await osResp.json().catch(() => ({}));
    return res.status(osResp.ok ? 200 : osResp.status).json({
      ok: osResp.ok,
      id: data.id || null,
      errors: data.errors || null
    });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err?.message || "Server error" });
  }
}
