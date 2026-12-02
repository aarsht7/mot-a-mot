import base64
import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("release_downloads", ROOT / "scripts/release_downloads.py")
downloads = importlib.util.module_from_spec(spec)
spec.loader.exec_module(downloads)
NOW = "2026-12-02T15:00:00Z"


def asset(identity="1", count=5, channel="development", name="mot-a-mot-dev.apk", tag="dev-latest"):
    return {"id": identity, "downloadCount": count, "channel": channel, "name": name,
            "release": tag, "createdAt": "2026-12-01T10:00:00Z"}


class CounterTests(unittest.TestCase):
    def test_both_channels_and_versions_are_summed(self):
        data = downloads.merge(None, [asset(), asset("2", 7, "user", "mot-a-mot.apk", "v1.0.0"),
                                      asset("3", 11, "user", "mot-a-mot.apk", "v1.1.0")], NOW)
        self.assertEqual({"development": 5, "user": 18, "all": 23}, data["totals"])

    def test_repeated_snapshots_do_not_count_downloads_twice(self):
        first = downloads.merge(None, [asset()], NOW)
        self.assertEqual(5, downloads.merge(first, [asset()], "later")["totals"]["all"])

    def test_growth_adds_only_new_downloads(self):
        first = downloads.merge(None, [asset()], NOW)
        next_data = downloads.merge(first, [asset(count=8)], "later")
        self.assertEqual(8, next_data["totals"]["all"])
        self.assertEqual(NOW, next_data["trackingStartedAt"])

    def test_archive_rename_keeps_original_count_and_new_apk_is_separate(self):
        first = downloads.merge(None, [asset()], NOW)
        next_data = downloads.merge(first, [asset(name="mot-a-mot-dev-build-1.apk", count=9),
                                            asset("2", 3)], "later")
        self.assertEqual(12, next_data["totals"]["development"])
        self.assertEqual(2, len(next_data["assets"]))

    def test_removed_assets_remain_in_cumulative_total(self):
        first = downloads.merge(None, [asset()], NOW)
        next_data = downloads.merge(first, [asset("2", 3)], "later")
        self.assertEqual(8, next_data["totals"]["all"])
        self.assertFalse(next_data["assets"][0]["available"])
        self.assertTrue(next_data["assets"][1]["available"])

    def test_lower_or_duplicate_api_counts_cannot_reduce_or_inflate_total(self):
        first = downloads.merge(None, [asset()], NOW)
        data = downloads.merge(first, [asset(count=3), asset(count=7), asset(count=4)], "later")
        self.assertEqual(7, data["totals"]["all"])

    def test_invalid_history_or_counts_fail_instead_of_resetting(self):
        for invalid in [{}, {"schemaVersion": 2}, {"schemaVersion": 1, "assets": "broken"}]:
            with self.subTest(invalid=invalid), self.assertRaises(downloads.DownloadError):
                downloads.merge(invalid, [], NOW)
        for count in [-1, True, "5", None]:
            with self.subTest(count=count), self.assertRaises(downloads.DownloadError):
                downloads.merge(None, [asset(count=count)], NOW)

    def test_duplicate_saved_ids_or_changed_channel_fail(self):
        first = downloads.merge(None, [asset()], NOW)
        with self.assertRaises(downloads.DownloadError):
            downloads.merge(first, [asset(channel="user", tag="v1.0.0")], NOW)
        first["assets"].append(dict(first["assets"][0]))
        with self.assertRaises(downloads.DownloadError):
            downloads.merge(first, [], NOW)

    def test_report_contains_separate_totals_and_data_link(self):
        output = downloads.report(downloads.merge(None, [asset()], NOW))
        self.assertIn("| Mot à Mot Dev | 5 |", output)
        self.assertIn("| Mot à Mot (user) | 0 |", output)
        self.assertIn("[downloads.json](downloads.json)", output)
        self.assertIn("rather than unique", output)

    def test_pagination_covers_all_releases_and_all_asset_pages(self):
        class Fake(downloads.GitHub):
            def __init__(self):
                self.root = "/repos/example/project"
                self.calls = []

            def request(self, method, path, payload=None):
                self.calls.append(path)
                if path == self.root + "/releases/latest":
                    return {"id": 201, "tag_name": "v1.0.0", "draft": False}
                if path == self.root + "/releases?per_page=100&page=1":
                    return [{"id": n, "tag_name": f"unrelated-{n}", "draft": False} for n in range(100)]
                if path == self.root + "/releases?per_page=100&page=2":
                    return [{"id": 200, "tag_name": "dev-latest", "draft": False},
                            {"id": 201, "tag_name": "v1.0.0", "draft": False},
                            {"id": 202, "tag_name": "v2.0.0", "draft": True}]
                if path == self.root + "/releases/200/assets?per_page=100&page=1":
                    return [{"id": n + 1, "name": f"archive-{n}.apk", "created_at": NOW, "download_count": 1} for n in range(100)]
                if path == self.root + "/releases/200/assets?per_page=100&page=2":
                    return [{"id": 101, "name": "current.apk", "created_at": NOW, "download_count": 2}]
                if path == self.root + "/releases/201/assets?per_page=100&page=1":
                    return [{"id": 102, "name": "mot-a-mot.apk", "created_at": NOW, "download_count": 3},
                            {"name": "source.zip"}, {"name": "SHA256SUMS"}]
                raise AssertionError(path)

        client = Fake()
        data = downloads.merge(None, downloads.snapshot(client), NOW)
        self.assertEqual({"development": 102, "user": 3, "all": 105}, data["totals"])
        self.assertEqual(102, len(data["assets"]))
        self.assertEqual(1, client.calls.count(client.root + "/releases/201/assets?per_page=100&page=1"))

    def test_latest_user_release_is_counted_when_the_release_index_is_stale(self):
        class StaleIndex:
            root = "/repos/example/project"

            def __init__(self, include_draft):
                self.include_draft = include_draft

            def pages(self, path):
                if path == self.root + "/releases":
                    yield {"id": 10, "tag_name": "dev-latest", "draft": False}
                    if self.include_draft:
                        yield {"id": 20, "tag_name": "v1.0.0", "draft": True}
                elif path == self.root + "/releases/10/assets":
                    yield {"id": 1, "name": "mot-a-mot-dev.apk", "created_at": NOW, "download_count": 2}
                elif path == self.root + "/releases/20/assets":
                    yield {"id": 2, "name": "mot-a-mot.apk", "created_at": NOW, "download_count": 7}
                else:
                    raise AssertionError(path)

            def request(self, method, path, payload=None):
                self_path = self.root + "/releases/latest"
                if method != "GET" or path != self_path:
                    raise AssertionError((method, path))
                return {"id": 20, "tag_name": "v1.0.0", "draft": False}

        for include_draft in [False, True]:
            with self.subTest(stale_draft=include_draft):
                data = downloads.merge(None, downloads.snapshot(StaleIndex(include_draft)), NOW)
                self.assertEqual({"development": 2, "user": 7, "all": 9}, data["totals"])
                self.assertEqual({"dev-latest", "v1.0.0"}, {item["release"] for item in data["assets"]})

    def test_no_stable_release_is_allowed_but_latest_lookup_errors_abort(self):
        class NoLatest:
            root = "/repos/example/project"

            def __init__(self, status):
                self.status = status

            def pages(self, path):
                return iter(())

            def request(self, *args):
                raise downloads.APIError(self.status)

        self.assertEqual([], downloads.snapshot(NoLatest(404)))
        for status in [403, 500]:
            with self.subTest(status=status), self.assertRaises(downloads.APIError):
                downloads.snapshot(NoLatest(status))

    def test_partial_snapshot_failure_makes_no_write(self):
        class Failing:
            root = "/repos/example/project"

            def request(self, method, path, payload=None):
                if method != "GET":
                    raise AssertionError("Must not write a partial snapshot")
                if path.endswith("/releases/latest"):
                    raise downloads.APIError(404)
                if "/git/ref/" in path:
                    return {"object": {"sha": "head"}}
                if "/contents/" in path:
                    raise downloads.APIError(404)
                raise AssertionError(path)

            def pages(self, path):
                if path.endswith("/releases"):
                    yield {"id": 10, "tag_name": "dev-latest", "draft": False}
                    return
                yield {"id": 1, "name": "current.apk", "created_at": NOW, "download_count": 5}
                raise downloads.APIError(403)

        with self.assertRaises(downloads.APIError):
            downloads.record(Failing(), NOW)

    def test_corrupt_saved_json_is_not_replaced(self):
        class Corrupt:
            root = "/repos/example/project"

            def request(self, *args):
                return {"encoding": "base64", "content": base64.b64encode(b"broken").decode()}

        with self.assertRaises(downloads.DownloadError):
            downloads.read_ledger(Corrupt(), "head")

    def test_conflicting_main_update_reloads_history_and_preserves_base_tree(self):
        class Racing:
            root = "/repos/example/project"

            def __init__(self):
                self.main = "old"
                self.trees = []
                self.patch_count = 0

            def pages(self, path):
                if path.endswith("/releases"):
                    yield {"id": 10, "tag_name": "dev-latest", "draft": False}
                else:
                    yield {"id": 1, "name": "current.apk", "created_at": NOW, "download_count": 5}

            def request(self, method, path, payload=None):
                if method == "GET" and path.endswith("/releases/latest"):
                    raise downloads.APIError(404)
                if method == "GET" and "/git/ref/" in path:
                    return {"object": {"sha": self.main}}
                if method == "GET" and "/contents/" in path:
                    previous = downloads.merge(None, [asset("2", 10, "user", "mot-a-mot.apk", "v1.0.0")], "earlier") if self.main == "new" else None
                    if previous is None:
                        raise downloads.APIError(404)
                    return {"encoding": "base64", "content": base64.b64encode(json.dumps(previous).encode()).decode()}
                if method == "GET" and "/git/commits/" in path:
                    return {"tree": {"sha": "tree-" + self.main}}
                if method == "POST" and path.endswith("/git/trees"):
                    self.trees.append(payload)
                    return {"sha": "new-tree"}
                if method == "POST" and path.endswith("/git/commits"):
                    return {"sha": "new-commit"}
                if method == "PATCH":
                    self.patch_count += 1
                    self.assert_false_force = payload["force"] is False
                    if self.patch_count == 1:
                        self.main = "new"
                        raise downloads.APIError(422)
                    return {}
                raise AssertionError((method, path))

        client = Racing()
        data = downloads.record(client, NOW)
        self.assertEqual(15, data["totals"]["all"])
        self.assertEqual(["tree-old", "tree-new"], [tree["base_tree"] for tree in client.trees])
        self.assertTrue(client.assert_false_force)
        self.assertEqual({downloads.DATA_PATH, downloads.REPORT_PATH}, {entry["path"] for entry in client.trees[-1]["tree"]})


if __name__ == "__main__":
    unittest.main()
