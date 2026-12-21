"""Offline protocol fixtures. No Codex subprocess, model or profile required."""

import asyncio
import base64
import json
import unittest
from unittest.mock import Mock

import bridge


class Authentication(unittest.IsolatedAsyncioTestCase):
    async def test_rejects_wrong_key(self):
        reader = asyncio.StreamReader()
        reader.feed_data(bridge.frame({"nonce": "0" * 64, "proof": "0" * 64}))
        writer = Mock(drain=unittest.mock.AsyncMock())
        with self.assertRaises(ValueError):
            await bridge.authenticate(reader, writer, "test")
        self.assertEqual(writer.write.call_count, 1)


class Protocol(unittest.TestCase):
    def setUp(self):
        self.events = []
        self.session = bridge.Session(Mock(), {})
        self.session.writer.write.side_effect = lambda line: self.events.append(json.loads(line))
        self.session.process = Mock()

    def result(self):
        return json.loads(self.session.process.stdin.write.call_args.args[0])

    def test_turn_has_inline_image_and_context(self):
        png = base64.b64encode(b"\x89PNG\r\n\x1a\n\0\0\0\rIHDR" + b"\0\0\0\1" * 5).decode()
        data = dict(text="why?", context={"dimension": "world"}, image=png, notes=["example"])
        params = bridge.turn(data, "thread", "high")
        self.assertEqual(params["threadId"], "thread")
        self.assertIn("example", params["input"][0]["text"])
        self.assertEqual(params["input"][1]["url"], "data:image/png;base64," + png)
        with self.assertRaises(ValueError):
            bridge.turn(dict(data, image="not a png"), "thread", "low")

    def test_stream_separates_summary_plan_and_final_without_replays(self):
        event = self.session.event
        event("item/started", {"item": {"id": "a", "phase": "commentary"}})
        for method, item in [("agentMessage", "a"), ("plan", "b"), ("agentMessage", "c")]:
            event(f"item/{method}/delta", {"itemId": item, "delta": item})
            event("item/completed", {"item": {"id": item, "type": method, "text": item}})
        event("item/reasoning/summaryTextDelta", {"itemId": "d", "delta": "summary"})
        event("item/completed", {"item": {"id": "d", "type": "reasoning", "summary": ["summary"]}})
        event("item/completed", {"item": {"id": "e", "type": "reasoning", "summary": ["fallback"]}})
        event("turn/completed", {"turn": {"status": "completed"}})
        self.assertEqual([(x["type"], x["text"]) for x in self.events],
                         [("plan", "a"), ("plan", "b"), ("message", "c"), ("plan", "summary"),
                          ("plan", "fallback"), ("done", "completed")])

    def test_multiple_answers_and_expiration(self):
        questions = [{"id": "q1", "question": "A?", "options": [{"label": "yes"}]},
                     {"id": "q2", "question": "B?"}]
        self.session.request(dict(id=78, method="item/tool/requestUserInput", params={"questions": questions}))
        self.session.answer(dict(id=1, text="yes"))
        self.session.process.stdin.write.assert_not_called()
        self.session.answer(dict(id=2, text="свой ответ"))
        self.assertEqual(self.result(), {"id": 78, "result": {"answers": {
            "q1": {"answers": ["yes"]}, "q2": {"answers": ["свой ответ"]}}}})
        self.session.request(dict(id=79, method="item/tool/requestUserInput", params={"questions": questions}))
        self.session.event("serverRequest/resolved", {"requestId": 79})
        self.session.answer(dict(id=3, text="late"))
        self.session.process.stdin.write.assert_called_once()

    def test_approval_is_explicit_and_scoped(self):
        self.session.request(dict(id="cmd", method="item/commandExecution/requestApproval",
                                  params={"command": "echo hello", "availableDecisions": ["decline", "cancel"]}))
        self.assertTrue(self.events[-1]["approval"])
        self.assertNotIn("accept", self.events[-1]["options"])
        with self.assertRaises(ValueError):
            self.session.answer(dict(id=1, text="accept"))
        self.session.process.stdin.write.assert_not_called()
        self.session.request(dict(id=7, method="item/fileChange/requestApproval", params={}))
        self.session.answer(dict(id=2, text="decline"))
        self.assertEqual(self.result(), {"id": 7, "result": {"decision": "decline"}})
        permissions = {"network": {"enabled": True}}
        self.session.request(dict(id=8, method=bridge.PERMISSIONS, params={"permissions": permissions}))
        self.session.answer(dict(id=3, text="accept"))
        self.assertEqual(self.result()["result"], {"permissions": permissions, "scope": "turn"})

    def test_region_is_inclusive_bounded_and_dimension_locked(self):
        args = {"min": [0, -64, 0], "max": [0, 10, 0]}
        self.assertEqual(bridge.region(args, "world"), dict(args, type="region", dimension="world"))
        for invalid in ([False, 1, 1], [1, 2], [0, 9999, 0], [0, -65, 0]):
            with self.assertRaises(ValueError):
                bridge.region(dict(args, max=invalid), "world")

    def test_dynamic_question(self):
        self.session.request(dict(id=9, method="item/tool/call", params={
            "tool": "pinpoint_ask", "arguments": {"question": "How?", "options": ["A", "B"]}}))
        self.session.answer(dict(id=1, text="C"))
        self.assertEqual(self.result()["result"]["contentItems"][0]["text"], "C")
