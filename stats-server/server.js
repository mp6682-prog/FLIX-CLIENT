import { randomUUID } from "node:crypto";
import { readFile, rename, writeFile } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { createServer } from "node:http";

const directory = dirname(fileURLToPath(import.meta.url));
const dashboardPath = resolve(directory, "dashboard.html");
const dataPath = resolve(process.env.STATS_DATA_FILE ?? resolve(directory, "stats.json"));
const port = Number(process.env.PORT ?? 3000);
const activeSessions = new Map();
const sessionLifetimeMs = 3 * 60 * 1000;
let totals = { launchesByVersion: {} };

try {
  totals = JSON.parse(await readFile(dataPath, "utf8"));
  if (!totals.launchesByVersion || typeof totals.launchesByVersion !== "object") {
    throw new Error("Stats data file has an invalid shape.");
  }
} catch (error) {
  if (error.code !== "ENOENT") throw error;
}

let writeQueue = Promise.resolve();
function persistTotals() {
  const temporaryPath = `${dataPath}.tmp`;
  writeQueue = writeQueue
    .then(() => writeFile(temporaryPath, JSON.stringify(totals, null, 2), "utf8"))
    .then(() => rename(temporaryPath, dataPath));
  return writeQueue;
}

function sendJson(response, status, value) {
  response.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store",
    "x-content-type-options": "nosniff",
  });
  response.end(JSON.stringify(value));
}

async function readJson(request) {
  let body = "";
  for await (const chunk of request) {
    body += chunk;
    if (body.length > 4096) throw new RangeError("Request body is too large.");
  }
  return JSON.parse(body);
}

function statsSnapshot() {
  const activeByVersion = {};
  const cutoff = Date.now() - sessionLifetimeMs;
  for (const [id, session] of activeSessions) {
    if (session.lastSeen < cutoff) {
      activeSessions.delete(id);
      continue;
    }
    activeByVersion[session.gameVersion] = (activeByVersion[session.gameVersion] ?? 0) + 1;
  }
  const launchesTotal = Object.values(totals.launchesByVersion)
    .reduce((sum, count) => sum + count, 0);
  return { launchesTotal, launchesByVersion: totals.launchesByVersion, activeByVersion };
}

async function handle(request, response) {
  const url = new URL(request.url, "http://localhost");
  if (request.method === "GET" && url.pathname === "/") {
    response.writeHead(200, {
      "content-type": "text/html; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
    });
    response.end(await readFile(dashboardPath));
    return;
  }
  if (request.method === "GET" && url.pathname === "/api/stats") {
    sendJson(response, 200, statsSnapshot());
    return;
  }
  if (request.method !== "POST") {
    sendJson(response, 404, { error: "Not found" });
    return;
  }

  let body;
  try {
    body = await readJson(request);
  } catch (error) {
    sendJson(response, error instanceof RangeError ? 413 : 400, { error: "Invalid JSON request" });
    return;
  }

  if (url.pathname === "/api/session/start") {
    if (typeof body.gameVersion !== "string" || !/^\d+\.\d+(?:\.\d+)?$/.test(body.gameVersion)) {
      sendJson(response, 400, { error: "Invalid game version" });
      return;
    }
    totals.launchesByVersion[body.gameVersion] =
      (totals.launchesByVersion[body.gameVersion] ?? 0) + 1;
    await persistTotals();
    const sessionId = randomUUID();
    activeSessions.set(sessionId, { gameVersion: body.gameVersion, lastSeen: Date.now() });
    sendJson(response, 201, { sessionId });
    return;
  }

  if (url.pathname === "/api/session/heartbeat" || url.pathname === "/api/session/end") {
    if (typeof body.sessionId !== "string") {
      sendJson(response, 400, { error: "Invalid session" });
      return;
    }
    const session = activeSessions.get(body.sessionId);
    if (!session) {
      sendJson(response, 404, { error: "Session expired" });
      return;
    }
    if (url.pathname.endsWith("/heartbeat")) {
      session.lastSeen = Date.now();
    } else {
      activeSessions.delete(body.sessionId);
    }
    response.writeHead(204, { "cache-control": "no-store" });
    response.end();
    return;
  }

  sendJson(response, 404, { error: "Not found" });
}

setInterval(() => statsSnapshot(), 30_000).unref();

const server = createServer((request, response) => {
  handle(request, response).catch(() => {
    if (!response.headersSent) sendJson(response, 500, { error: "Internal server error" });
    else response.destroy();
  });
});

server.listen(port, "0.0.0.0", () => {
  console.log(`Flix aggregate stats dashboard listening on port ${port}`);
});
