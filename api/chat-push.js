// Place this file at: api/chat-push.js inside your Vercel repo (next to index.html — do NOT edit index.html!)
// Required Vercel Environment Variables (Settings -> Environment Variables -> Redeploy):
//   ONESIGNAL_APP_ID    = 4f232aa6-5657-4840-8ca4-1f090e68a73d
//   ONESIGNAL_REST_KEY  = <Your OneSignal REST / App API Key>
//   CHAT_PUSH_SECRET    = novapulse_chat_v1_secret   (optional; matches app default)

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");

  if (req.method === "OPTIONS") {
    return res.status(200).end();
  }
  // Fast warm-up ping endpoint so opening chat keeps the Vercel function warm (0ms cold start!)
  if (req.method === "GET") {
    return res.status(200).json({ ok: true, warm: true });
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
    const roomInviteCode = String(body.roomInviteCode || "").trim().slice(0, 24);
    const roomInviteName = String(body.roomInviteName || "").trim().slice(0, 80);
    const mediaType = String(body.mediaType || "").trim().toUpperCase().slice(0, 16);
    const isViewOnce = Boolean(body.isViewOnce);
    const voiceDurationMs = Number(body.voiceDurationMs || 0);
    const tsMs = Number(body.tsMs || Date.now());
    const isAiReply = Boolean(body.isAiReply);

    if (!targetAuthUid && !targetFzUid) {
      return res.status(400).json({ ok: false, error: "Missing target user ID" });
    }

    const previewText = text
      ? text
      : (roomInviteCode
          ? `Live Room Invite: ${roomInviteName || roomInviteCode}`
          : (songTitle
              ? `Shared a song: ${songTitle}${songArtist ? ` — ${songArtist}` : ""}`
              : "New message"));

    const authHeader =
      /^key\s+/i.test(restKey) || /^basic\s+/i.test(restKey)
        ? restKey
        : (restKey.startsWith("os_v2_") ? `Key ${restKey}` : `Basic ${restKey}`);

    // CRITICAL FOR INSTANT DELIVERY (ZERO 10-MIN DOZE DELAY):
    // 1. Non-collapsible push (no collapse key) so Android Doze NEVER batches/defers it!
    // 2. priority: 10 -> FCM High Priority wakes sleeping/locked devices immediately
    // 3. existing_android_channel_id -> routes directly into IMPORTANCE_HIGH heads-up channel
    const basePayload = {
      app_id: appId,
      target_channel: "push",
      headings: { en: isAiReply ? `Nova AI • ${fromName}` : fromName },
      contents: { en: previewText },
      existing_android_channel_id: "novapulse_friend_chat_v1",
      android_group: `nova_chat_${fromUid || "friend"}`,
      android_accent_color: "FF2AABEE",
      android_visibility: 1,
      small_icon: "ic_clock",
      large_icon: "ic_app_logo",
      priority: 10,
      ttl: 259200,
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
        roomInviteCode,
        roomInviteName,
        mediaType,
        isViewOnce,
        voiceDurationMs,
        tsMs,
        isAiReply
      }
    };

    async function dispatchOneSignal(targetPatch) {
      const osResp = await fetch("https://api.onesignal.com/notifications", {
        method: "POST",
        headers: {
          "Content-Type": "application/json; charset=utf-8",
          "Authorization": authHeader
        },
        body: JSON.stringify({ ...basePayload, ...targetPatch })
      });
      const data = await osResp.json().catch(() => ({}));
      const hasValidId = Boolean(data && typeof data.id === "string" && data.id.length > 0);
      const hasInvalidAliases = Boolean(data && data.errors && data.errors.invalid_aliases);
      return { ok: osResp.ok && hasValidId && !hasInvalidAliases, status: osResp.status, data };
    }

    let result = null;
    if (targetAuthUid) {
      result = await dispatchOneSignal({
        include_aliases: { external_id: [targetAuthUid] }
      });
      // Automatic fallback to fz_uid tag if external_id alias wasn't subscribed / switched account!
      if (!result.ok && targetFzUid) {
        const fb = await dispatchOneSignal({
          filters: [{ field: "tag", key: "fz_uid", relation: "=", value: targetFzUid }]
        });
        if (fb.ok || !result.data?.id) {
          result = fb;
        }
      }
    } else {
      result = await dispatchOneSignal({
        filters: [{ field: "tag", key: "fz_uid", relation: "=", value: targetFzUid }]
      });
    }

    return res.status(result.ok ? 200 : (result.status || 502)).json({
      ok: result.ok,
      id: result.data?.id || null,
      errors: result.data?.errors || null
    });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err?.message || "Server error" });
  }
}
