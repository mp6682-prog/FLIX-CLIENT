# Flix aggregate stats server

This dependency-free Node.js server provides a dashboard and API for **opt-in,
anonymous aggregate counts**. It stores launch totals by Minecraft version and
holds random, short-lived session IDs in memory only to estimate active
sessions. It does not record usernames, account IDs, server addresses, chat,
or per-player histories.

Run locally with Node.js 20 or newer:

```bash
node stats-server/server.js
```

Open `http://localhost:3000` for the dashboard. For a public deployment, put
the server behind HTTPS and configure the resulting origin URL in the
launcher's Settings page. HTTP is accepted by the launcher only for localhost.
Set `PORT` and `STATS_DATA_FILE` in the hosting environment if needed. Persist
the data file path across deployments to retain aggregate launch totals.

The service itself does not log request addresses, but the hosting provider or
reverse proxy may keep access logs. Review and configure those logs before
sharing the endpoint. The dashboard exposes aggregate counts publicly and has
no administrator authentication.
