"""Screenshot-only MCP bridge. No model-controlled shell, files, or ADB commands."""

import argparse
import base64
import json
from pathlib import Path
import re
import struct
import subprocess
import sys
import time


def text(value):
    return {"type": "text", "text": value}


def tool(name, description, properties=None, required=None):
    return {"name": name, "description": description, "inputSchema": {
        "type": "object", "properties": properties or {},
        "required": required or [], "additionalProperties": False}}


NUMBER = {"type": "integer", "minimum": 0, "maximum": 10000}
REASON = {"type": "string", "minLength": 1, "maxLength": 300}
TOOLS = [
    tool("observe", "See the current screen; returns an evidence ID and PNG."),
    tool("tap", "Touch a point seen in the last screenshot. Hold for long press.",
         {"x": NUMBER, "y": NUMBER, "hold_ms": {"type": "integer", "minimum": 0,
          "maximum": 1500}, "reason": REASON}, ["x", "y", "reason"]),
    tool("swipe", "Drag between two points seen in the last screenshot.",
         {**{key: NUMBER for key in ("x1", "y1", "x2", "y2")}, "reason": REASON},
         ["x1", "y1", "x2", "y2", "reason"]),
    tool("type_text", "Type synthetic ASCII text into the visibly focused input.",
         {"value": {"type": "string", "minLength": 1, "maxLength": 120},
          "reason": REASON}, ["value", "reason"]),
    tool("back", "Press Android Back.", {"reason": REASON}, ["reason"]),
    tool("wait", "Wait for visible loading, up to five seconds.",
         {"seconds": {"type": "integer", "minimum": 1, "maximum": 5}}, ["seconds"]),
    tool("save_report", "Save the Polish final report. Fixed destination; no file access.",
         {"markdown": {"type": "string", "minLength": 1, "maxLength": 100000}},
         ["markdown"]),
]


def validate(name, args):
    schema = next((item["inputSchema"] for item in TOOLS if item["name"] == name), None)
    if schema is None or not isinstance(args, dict):
        raise ValueError("Unknown tool or invalid arguments")
    if set(args) - set(schema["properties"]) or set(schema["required"]) - set(args):
        raise ValueError("Unexpected or missing arguments")
    for key, value in args.items():
        rule = schema["properties"][key]
        if rule["type"] == "integer":
            if type(value) is not int or not rule["minimum"] <= value <= rule["maximum"]:
                raise ValueError("Invalid integer argument")
        elif not isinstance(value, str) or not rule["minLength"] <= len(value) <= rule["maxLength"]:
            raise ValueError("Invalid text argument")


class Controller:
    def __init__(self, manifest):
        self.run_dir = manifest.parent
        self.config = json.loads(manifest.read_text(encoding="utf-8"))
        self.serial = self.config["serial"]
        if not re.fullmatch(r"emulator-\d+", self.serial):
            raise ValueError("Only an emulator is permitted")
        self.adb = self.config["adb"]
        self.server_port = self.config["adb_server_port"]
        self.sequence = 0
        self.actions = 0
        self.size = None
        name = self.command("emu", "avd", "name").decode().splitlines()[0].strip()
        if name != self.config["avd"] or not re.fullmatch(r"BeamDocs_FirstUser_[a-f0-9]{12}", name):
            raise ValueError("Device is not the dedicated disposable QA emulator")
        if (self.run_dir / "events.jsonl").exists():
            raise ValueError("This session was already used; prepare a fresh session")

    def command(self, *args):
        result = subprocess.run([self.adb, "-P", str(self.server_port), "-s", self.serial, *args],
                                capture_output=True, timeout=20, check=False)
        if result.returncode:
            raise RuntimeError("Emulator operation failed; operator investigation required")
        return result.stdout

    def record(self, event):
        event["time"] = time.time()
        with (self.run_dir / "events.jsonl").open("a", encoding="utf-8") as stream:
            stream.write(json.dumps(event, ensure_ascii=False) + "\n")

    def observe(self):
        data = self.command("exec-out", "screencap", "-p")
        if data[:8] != b"\x89PNG\r\n\x1a\n" or len(data) < 24:
            raise RuntimeError("No valid screenshot received")
        self.size = struct.unpack(">II", data[16:24])
        self.sequence += 1
        evidence = f"screen-{self.sequence:04d}.png"
        (self.run_dir / evidence).write_bytes(data)
        self.record({"screen": evidence})
        return [text(f"Evidence: {evidence}; size: {self.size[0]}x{self.size[1]}"),
                {"type": "image", "mimeType": "image/png",
                 "data": base64.b64encode(data).decode("ascii")}]

    def point(self, x, y):
        if self.size is None or not (0 <= x < self.size[0] and 0 <= y < self.size[1]):
            raise ValueError("Observe first and use coordinates inside the visible screen")

    def call(self, name, args):
        validate(name, args)
        if name == "save_report":
            (self.run_dir / "report.md").write_text(args["markdown"], encoding="utf-8")
            self.record({"report_saved": True})
            return [text("Report saved as report.md")]
        if self.actions >= 160:
            return [text("Session limit reached. Save the report; mark remaining tasks untested.")]
        if name == "observe":
            self.actions += 1
            return self.observe()
        if self.size is None:
            raise ValueError("Observe the screen before interacting")
        command = None
        if name == "tap":
            self.point(args["x"], args["y"])
            x, y = str(args["x"]), str(args["y"])
            hold = args.get("hold_ms", 0)
            command = ("shell", "input", "swipe", x, y, x, y, str(hold)) if hold else (
                "shell", "input", "tap", x, y)
        elif name == "swipe":
            self.point(args["x1"], args["y1"])
            self.point(args["x2"], args["y2"])
            command = ("shell", "input", "swipe", *[
                str(args[key]) for key in ("x1", "y1", "x2", "y2")], "400")
        elif name == "type_text":
            # ADB invokes a remote shell: reject all metacharacters, including %s escapes.
            if not re.fullmatch(r"[A-Za-z0-9 .,/@_+\-]+", args["value"]):
                raise ValueError("Use synthetic ASCII letters, digits and simple punctuation")
            command = ("shell", "input", "text", "'" + args["value"].replace(" ", "%s") + "'")
        elif name == "back":
            command = ("shell", "input", "keyevent", "4")
        self.actions += 1
        self.record({"action": name, "arguments": args,
                     "before": f"screen-{self.sequence:04d}.png"})
        if command:
            self.command(*command)
            time.sleep(0.5)
        else:
            time.sleep(args["seconds"])
        return self.observe()


def serve(controller, source=sys.stdin, destination=sys.stdout, tool_definitions=None):
    for line in source:
        request = json.loads(line)
        if "id" not in request:
            continue
        method = request.get("method")
        response = {"jsonrpc": "2.0", "id": request["id"]}
        if method == "initialize":
            response["result"] = {"protocolVersion": "2024-11-05",
                                  "capabilities": {"tools": {}},
                                  "serverInfo": {"name": "first-user-screen", "version": "1.0.0"}}
        elif method == "tools/list":
            response["result"] = {"tools": TOOLS if tool_definitions is None else tool_definitions}
        elif method == "ping":
            response["result"] = {}
        elif method == "tools/call":
            try:
                params = request.get("params", {})
                response["result"] = {"content": controller.call(
                    params.get("name"), params.get("arguments", {}))}
            except (ValueError, RuntimeError, OSError, subprocess.SubprocessError) as error:
                # Never send command stderr, device paths or app logs to the model.
                message = str(error) if isinstance(error, (ValueError, RuntimeError)) else "Controller operation failed"
                response["result"] = {"content": [text(message)], "isError": True}
        else:
            response["error"] = {"code": -32601, "message": "Method not supported"}
        destination.write(json.dumps(response) + "\n")
        destination.flush()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--manifest", type=Path, required=True)
    serve(Controller(parser.parse_args().manifest.resolve()))
