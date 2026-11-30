"""The bundled education pack (assets/learning/lessons_tr.json) must stay valid: Quran references exist,
lessons follow the app's curriculum outline, no legacy categories, no duplicated paragraphs (§8–§12)."""
import os
import subprocess
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def test_lesson_pack_is_valid_and_up_to_date():
    result = subprocess.run([sys.executable, os.path.join(ROOT, "tools", "content", "build_lessons.py"), "--check"],
                            capture_output=True, text=True, cwd=ROOT)
    assert result.returncode == 0, result.stdout + result.stderr
