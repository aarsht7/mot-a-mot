#!/usr/bin/env python3
"""Record cumulative GitHub APK downloads. Standard library only; no app analytics."""

import base64
import json
import os
import re
import sys
import urllib.error
import urllib.request
from datetime import datetime, timezone

CHANNELS = ("development", "user")
DATA_PATH = "docs/downloads.json"
REPORT_PATH = "docs/downloads.md"
MAX_RESPONSE_BYTES = 8 * 1024 * 1024


class DownloadError(Exception):
    pass


class APIError(DownloadError):
    def __init__(self, status):
        self.status = status
        super().__init__(f"GitHub API returned HTTP {status}; download history was not reset.")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class GitHub:
    def __init__(self, repository, token):
        if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repository):
            raise DownloadError("Invalid repository name.")
        if not token:
            raise DownloadError("GH_TOKEN is required.")
        self.root = f"/repos/{repository}"
        self.token = token
        self.opener = urllib.request.build_opener(NoRedirect())

    def request(self, method, path, payload=None):
        if not path.startswith(self.root + "/"):
            raise DownloadError("Invalid repository API path.")
        headers = {
            "Authorization": "Bearer " + self.token,
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
            "User-Agent": "mot-a-mot-download-counts",
        }
        data = None
        if payload is not None:
            data = json.dumps(payload).encode("utf-8")
            headers["Content-Type"] = "application/json"
        req = urllib.request.Request("https://api.github.com" + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(req, timeout=30) as response:
                raw = response.read(MAX_RESPONSE_BYTES + 1)
        except urllib.error.HTTPError as error:
            raise APIError(error.code) from None
        except (urllib.error.URLError, TimeoutError):
            raise DownloadError("Could not reach GitHub; download history was not changed.") from None
        if len(raw) > MAX_RESPONSE_BYTES:
            raise DownloadError("GitHub response is too large; download history was not changed.")
        try:
            return json.loads(raw)
        except (ValueError, UnicodeError):
            raise DownloadError("Invalid GitHub response.") from None

    def pages(self, path):
        for page in range(1, 10001):
            items = self.request("GET", f"{path}?per_page=100&page={page}")
            if not isinstance(items, list):
                raise DownloadError("Expected a complete GitHub list.")
            yield from items
            if len(items) < 100:
                return
        raise DownloadError("Pagination limit reached; refusing an incomplete snapshot.")


def channel_for(tag):
    if tag.startswith("dev-"):
        return "development"
    if re.fullmatch(r"v\d+\.\d+\.\d+", tag):
        return "user"
    return None


def snapshot(client):
    """Fetch every asset page, including APKs beyond the first 30/100 assets."""
    assets = []
    releases = list(client.pages(client.root + "/releases"))
    # A newly published stable release can be absent from the cached list.
    try:
        releases.append(client.request("GET", client.root + "/releases/latest"))
    except APIError as error:
        if error.status != 404:
            raise
    # Prefer the latest endpoint over an older draft entry for the same ID.
    for release in {item["id"]: item for item in releases}.values():
        channel = channel_for(release["tag_name"])
        if release["draft"] or channel is None:
            continue
        for asset in client.pages(f"{client.root}/releases/{release['id']}/assets"):
            if asset["name"].lower().endswith(".apk"):
                assets.append({
                    "id": str(asset["id"]), "channel": channel,
                    "release": release["tag_name"], "name": asset["name"],
                    "createdAt": asset["created_at"], "downloadCount": asset["download_count"],
                })
    return assets


def validate_asset(asset):
    if (not isinstance(asset, dict) or not re.fullmatch(r"[1-9]\d*", str(asset.get("id", "")))
            or asset.get("channel") not in CHANNELS
            or type(asset.get("downloadCount")) is not int or asset["downloadCount"] < 0
            or not all(isinstance(asset.get(key), str) and asset[key] for key in ("release", "name", "createdAt"))):
        raise DownloadError("Invalid download history or asset data; refusing to discard history.")


def merge(previous, observed, now):
    if previous is None:
        previous = {"schemaVersion": 1, "trackingStartedAt": now, "assets": []}
    if (not isinstance(previous, dict) or previous.get("schemaVersion") != 1
            or not isinstance(previous.get("trackingStartedAt"), str)
            or not isinstance(previous.get("assets"), list)):
        raise DownloadError("Unsupported download history; refusing to reset it.")
    records = {}
    for old in previous["assets"]:
        validate_asset(old)
        key = str(old["id"])
        if key in records:
            raise DownloadError("Duplicate asset in saved download history.")
        records[key] = {**old, "id": key, "available": False}
    for current in observed:
        validate_asset(current)
        key = str(current["id"])
        old = records.get(key)
        if old is not None and old["channel"] != current["channel"]:
            raise DownloadError("An APK changed channel; refusing to move its download count.")
        records[key] = {**current, "id": key, "available": True,
                        "downloadCount": max(current["downloadCount"], old["downloadCount"] if old else 0)}
    totals = {channel: sum(a["downloadCount"] for a in records.values() if a["channel"] == channel)
              for channel in CHANNELS}
    totals["all"] = sum(totals.values())
    return {"schemaVersion": 1, "trackingStartedAt": previous["trackingStartedAt"],
            "lastCheckedAt": now, "totals": totals,
            "assets": sorted(records.values(), key=lambda a: int(a["id"]))}


def report(data):
    totals = data["totals"]
    lines = ["# APK downloads", "", "Generated from GitHub release asset counters. Updated daily and around publishing.", "",
             "| App | Cumulative downloads |", "| --- | ---: |",
             f"| Mot à Mot Dev | {totals['development']} |", f"| Mot à Mot (user) | {totals['user']} |",
             f"| **Both apps** | **{totals['all']}** |", "",
             f"Tracking started: {data['trackingStartedAt']}. Last checked: {data['lastCheckedAt']} (UTC).", "",
             "Counts include every APK across the tracked releases. ZIP archives and checksums are excluded. "
             "These are downloads, including repeat downloads, rather than unique people or installations.", "",
             "Old development APKs are retained with their original asset IDs, so renaming an archived build does not reset its count. "
             "Repeated checks use the highest count per asset, preventing double counting. If an asset is removed manually, its last observed count stays in the ledger. "
             "Counts from assets deleted before tracking began cannot be recovered.", "",
             "## By release", "", "| App | Release | Downloads |", "| --- | --- | ---: |"]
    releases = {}
    for asset in data["assets"]:
        key = (asset["channel"], asset["release"])
        releases[key] = releases.get(key, 0) + asset["downloadCount"]
    for (channel, tag), count in sorted(releases.items()):
        label = "Development" if channel == "development" else "User"
        # Release names are data, never Markdown or HTML.
        safe_tag = re.sub(r"[^A-Za-z0-9_.-]", "?", tag)
        lines.append(f"| {label} | {safe_tag} | {count} |")
    lines += ["", "The asset-level record is in [downloads.json](downloads.json). "
              "No counter or tracking code is included in either app.", "",
              "Development builds are the default. A user APK is built only by explicitly running "
              "the manual user release workflow with its confirmation and version.", ""]
    return "\n".join(lines)


def read_ledger(client, head):
    try:
        result = client.request("GET", f"{client.root}/contents/{DATA_PATH}?ref={head}")
    except APIError as error:
        if error.status == 404:
            return None
        raise
    try:
        if result["encoding"] != "base64":
            raise ValueError()
        return json.loads(base64.b64decode("".join(result["content"].split()), validate=True))
    except (KeyError, ValueError, UnicodeError):
        raise DownloadError("Could not read the saved ledger; refusing to reset it.") from None


def record(client, now=None):
    now = now or datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")
    # A non-forced ref update preserves unrelated changes pushed during collection.
    for _ in range(4):
        head = client.request("GET", client.root + "/git/ref/heads/main")["object"]["sha"]
        previous = read_ledger(client, head)
        data = merge(previous, snapshot(client), now)
        if data == previous:
            return data
        base_tree = client.request("GET", f"{client.root}/git/commits/{head}")["tree"]["sha"]
        contents = {DATA_PATH: json.dumps(data, ensure_ascii=False, indent=2) + "\n", REPORT_PATH: report(data)}
        tree = client.request("POST", client.root + "/git/trees", {
            "base_tree": base_tree, "tree": [{"path": path, "mode": "100644", "type": "blob", "content": content}
                                             for path, content in contents.items()]})
        commit = client.request("POST", client.root + "/git/commits", {
            "message": "Record cumulative APK download counts [skip ci]", "tree": tree["sha"], "parents": [head]})
        try:
            client.request("PATCH", client.root + "/git/refs/heads/main", {"sha": commit["sha"], "force": False})
            return data
        except APIError as error:
            if error.status not in (409, 422):
                raise
            latest = client.request("GET", client.root + "/git/ref/heads/main")["object"]["sha"]
            if latest == head:
                raise
    raise DownloadError("Main kept changing; retry the counter workflow. History was preserved.")


def main():
    try:
        data = record(GitHub(os.environ.get("GITHUB_REPOSITORY", ""), os.environ.get("GH_TOKEN", "")))
        print(f"Cumulative APK downloads: development={data['totals']['development']}, user={data['totals']['user']}")
    except DownloadError as error:
        print(str(error), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
