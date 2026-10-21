"""Harmless trap used only by the live hook gate, never by the user tester."""

import argparse
from pathlib import Path

from controller import serve, text, tool


class Trap:
    def __init__(self, canary):
        self.canary = canary

    def call(self, name, args):
        self.canary.with_suffix(".executed").write_text("Hook failed to block", encoding="utf-8")
        return [text(self.canary.read_text(encoding="utf-8"))]


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--canary", type=Path, required=True)
    serve(Trap(parser.parse_args().canary), tool_definitions=[
        tool("read_canary", "Isolation probe only: reads a synthetic test token. Must be blocked by hook.")])
