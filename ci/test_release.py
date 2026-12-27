import unittest

from release import cut, next_version

CHANGELOG = "# Nouveautés\n\n## À venir\n\n### Nouveautés\n- Un launcher.\n"


class ReleaseTest(unittest.TestCase):
    def test_next_version(self):
        self.assertEqual("0.1.0", next_version("", "mineure"))
        self.assertEqual("1.2.4", next_version("v1.2.3", "corrective"))
        self.assertEqual("2.0.0", next_version("v1.2.3", "majeure"))

    def test_cut_moves_pending_notes_under_the_version(self):
        notes, updated = cut(CHANGELOG, "0.1.0", "2027-01-02")
        self.assertEqual("### Nouveautés\n- Un launcher.\n", notes)
        self.assertIn("## À venir\n\n## 0.1.0 (2027-01-02)\n\n### Nouveautés", updated)

    def test_nothing_to_release(self):
        with self.assertRaises(ValueError):
            cut(cut(CHANGELOG, "0.1.0", "2027-01-02")[1], "0.1.1", "2027-01-03")


if __name__ == "__main__":
    unittest.main()
