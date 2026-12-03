export default {
  async fetch(request, env) {
    if (request.method === "GET") {
      return new Response("Lumas Release Bot is running.", { status: 200 });
    }

    if (request.method !== "POST") {
      return new Response("Method Not Allowed", { status: 405 });
    }

    let update;
    try {
      update = await request.json();
    } catch {
      return new Response("Bad Request", { status: 400 });
    }

    const message = update?.message;
    const chatId = message?.chat?.id;
    const text = (message?.text || "").trim();

    if (!chatId || !text) {
      return new Response("OK", { status: 200 });
    }

    const command = text.split(/\s+/)[0].split("@")[0].toLowerCase();

    if (command === "/start" || command === "/help") {
      await sendTelegramMessage(
        env.TELEGRAM_BOT_TOKEN,
        chatId,
        "Lumas Android Release Bot\n\nSend /workflow to trigger the signed release APK build and receive the APK here when it finishes."
      );
      return new Response("OK", { status: 200 });
    }

    if (command === "/workflow") {
      const owner = env.GITHUB_OWNER || "d0x-dev";
      const repo = env.GITHUB_REPO || "lumas-andriod";
      const workflow = env.GITHUB_WORKFLOW || "release-build.yml";
      const ref = env.GITHUB_REF || "master";

      const ghResp = await fetch(
        `https://api.github.com/repos/${owner}/${repo}/actions/workflows/${workflow}/dispatches`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${env.GITHUB_TOKEN}`,
            Accept: "application/vnd.github+json",
            "User-Agent": "lumas-release-bot",
            "X-GitHub-Api-Version": "2022-11-28",
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            ref,
            inputs: {
              chat_id: String(chatId),
            },
          }),
        }
      );

      if (ghResp.status === 204) {
        await sendTelegramMessage(
          env.TELEGRAM_BOT_TOKEN,
          chatId,
          "Triggered signed release build workflow! I will send the APK here as soon as the build completes (~2 mins)."
        );
      } else {
        const errText = await ghResp.text();
        await sendTelegramMessage(
          env.TELEGRAM_BOT_TOKEN,
          chatId,
          `Failed to trigger workflow (HTTP ${ghResp.status}): ${errText.slice(0, 300)}`
        );
      }

      return new Response("OK", { status: 200 });
    }

    return new Response("OK", { status: 200 });
  },
};

async function sendTelegramMessage(botToken, chatId, text) {
  await fetch(`https://api.telegram.org/bot${botToken}/sendMessage`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      chat_id: chatId,
      text,
    }),
  });
}
