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
    return res.status(200).json({ ok: true, warm: true, version: "ultra_v3" });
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

    const targetSubId = String(body.targetSubId || "").trim();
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

    if (!targetSubId && !targetAuthUid && !targetFzUid) {
      return res.status(400).json({ ok: false, error: "Missing target user ID" });
    }

    const previewText = text
      ? text
      : (mediaType === "STICKER"
          ? "Sent a sticker"
          : (roomInviteCode
              ? `Live Room Invite: ${roomInviteName || roomInviteCode}`
              : (songTitle
                  ? `Shared a song: ${songTitle}${songArtist ? ` — ${songArtist}` : ""}`
                  : "New message")));

    const authHeader =
      /^key\s+/i.test(restKey) || /^basic\s+/i.test(restKey)
        ? restKey
        : (restKey.startsWith("os_v2_") ? `Key ${restKey}` : `Basic ${restKey}`);

    // ULTRA PRO MAX INSTANT DELIVERY PAYLOAD:
    // 1. Direct include_subscription_ids FIRST -> ZERO external_id alias lag!
    // 2. Non-collapsible (no collapse key) -> Android Doze NEVER defers or batches it!
    // 3. priority: 10 + isAndroid: true -> FCM High Priority wakes sleeping/locked devices immediately!
    const basePayload = {
      app_id: appId,
      target_channel: "push",
      isAndroid: true,
      headings: { en: isAiReply ? `Nova AI • ${fromName}` : fromName },
      contents: { en: previewText },
      existing_android_channel_id: "novapulse_friend_chat_v1",
      android_group: `nova_chat_${fromUid || "friend"}`,
      android_accent_color: "FF2AABEE",
      android_visibility: 1,
      android_sound: "default",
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

    function hasDeliveryError(data) {
      if (!data) return true;
      const hasValidId = typeof data.id === "string" && data.id.trim().length > 0;
      if (!hasValidId) return true;
      if (Array.isArray(data.errors) && data.errors.length > 0) return true;
      if (data.errors && typeof data.errors === "object" && Object.keys(data.errors).length > 0) return true;
      if (typeof data.recipients === "number" && data.recipients === 0) return true;
      return false;
    }

    async function dispatchOneSignal(label, targetPatch) {
      const osResp = await fetch("https://api.onesignal.com/notifications", {
        method: "POST",
        headers: {
          "Content-Type": "application/json; charset=utf-8",
          "Authorization": authHeader
        },
        body: JSON.stringify({ ...basePayload, ...targetPatch })
      });
      const data = await osResp.json().catch(() => ({}));
      const ok = osResp.ok && !hasDeliveryError(data);
      return { ok, label, status: osResp.status, data };
    }

    // 3-Tier Waterfall: Direct Device Sub ID -> External Auth UID -> Friend Zone Tag
    const attempts = [];
    if (targetSubId) {
      attempts.push(["sub_id", { include_subscription_ids: [targetSubId] }]);
    }
    if (targetAuthUid) {
      attempts.push(["external_id", { include_aliases: { external_id: [targetAuthUid] } }]);
    }
    if (targetFzUid) {
      attempts.push(["fz_uid", { filters: [{ field: "tag", key: "fz_uid", relation: "=", value: targetFzUid }] }]);
    }

    let finalRes = null;
    for (const [label, patch] of attempts) {
      const r = await dispatchOneSignal(label, patch);
      finalRes = r;
      if (r.ok) break;
    }

    return res.status(finalRes?.ok ? 200 : (finalRes?.status || 502)).json({
      ok: Boolean(finalRes?.ok),
      usedTarget: finalRes?.label || null,
      id: finalRes?.data?.id || null,
      errors: finalRes?.data?.errors || null
    });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err?.message || "Server error" });
  }
}
