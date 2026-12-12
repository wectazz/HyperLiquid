import unittest
from ci_metadata import metadata


class MetadataTests(unittest.TestCase):
    defaults = {"hyperliquidVersionName": "0.6.39-experimental", "hyperliquidVersionCode": "94"}

    def test_empty_version_builds_without_publishing_even_with_prerelease_selected(self):
        result = metadata("   ", "", "true", True, self.defaults)
        self.assertEqual("false", result["publish"])
        self.assertEqual("", result["tag"])
        self.assertEqual("0.6.39-experimental", result["version"])

    def test_manual_version_controls_apk_version_and_release_tag(self):
        result = metadata(" v1.2.3-beta.1 ", "101", "true", True, self.defaults)
        self.assertEqual("true", result["publish"])
        self.assertEqual("1.2.3-beta.1", result["version"])
        self.assertEqual("v1.2.3-beta.1", result["tag"])
        self.assertEqual("101", result["version_code"])
        self.assertEqual("true", result["prerelease"])

    def test_push_cannot_publish(self):
        self.assertEqual("false", metadata("1.2.3", "", "false", False, self.defaults)["publish"])

    def test_regular_release(self):
        self.assertEqual("false", metadata("1.2.3", "", "false", True, self.defaults)["prerelease"])

    def test_short_version_names_are_preserved(self):
        for value in ["1", "1.0", "1.0.0", "1.0.1", "v1", "1-beta.1", "v1.0-beta",
                      "1.0.1-beta", "1.0.1-beta1", "1.0.1-beta12", "1.0.1-beta.2", "1.0.1-beta-3"]:
            with self.subTest(value=value):
                result = metadata(value, "1", "false", True, self.defaults)
                self.assertEqual(value.removeprefix("v"), result["version"])
                self.assertEqual("v" + value.removeprefix("v"), result["tag"])
                self.assertEqual("1", result["version_code"])
                self.assertEqual("true", result["publish"])

    def test_shell_and_output_injection_are_rejected(self):
        for value in ["1.2.3\npublish=true", "$(id)", "1.2.3;exit", "../1.2.3", "--draft"]:
            with self.subTest(value=value), self.assertRaises(ValueError):
                metadata(value, "", "false", True, self.defaults)

    def test_invalid_version_codes(self):
        for code in ["0", "-1", "2100000001", "1\nx=y", "abc"]:
            with self.subTest(code=code), self.assertRaises(ValueError):
                metadata("1.2.3", code, "false", True, self.defaults)


if __name__ == "__main__":
    unittest.main()
