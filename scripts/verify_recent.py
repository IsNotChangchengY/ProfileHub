"""独立复核 MV-4 三端，不进入 1.21.5 发布目录。"""

import argparse
from pathlib import Path

from verify_early import inspect_target

TARGETS = {"1.21.8": ("58.1.26", "21.8.57"), "1.21.11": ("61.2.6", "21.11.48")}


def inspect(mc, output=None):
    return inspect_target(mc, TARGETS[mc], "recent", False, output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mc", choices=TARGETS)
    parser.add_argument("--check-dir", type=Path)
    args = parser.parse_args()
    print(inspect(args.mc, args.check_dir), end="")
