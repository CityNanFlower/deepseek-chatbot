#!/usr/bin/env python3
"""生成 contracts/fixtures 下的 Portable v3 golden 归档（可重复执行）。

用法：python contracts/tools/make_fixtures.py
输出：contracts/fixtures/*.zip + *.expected.json
"""
import base64
import json
import os
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "contracts", "fixtures")

# 1x1 透明 PNG
PNG = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
)

TS = "2026-11-01T09:00:00.000Z"
TS2 = "2026-11-01T09:05:00.000Z"


def dump(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def write_zip(name, entries):
    path = os.path.join(OUT, name)
    with zipfile.ZipFile(path, "w", zipfile.ZIP_STORED) as z:
        for entry_name, payload in entries:
            if isinstance(payload, (dict, list)):
                payload = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            z.writestr(entry_name, payload)
    print("wrote", path)


def manifest(version=3):
    return {"export_format_version": version}


def index(entries):
    return entries


def session_official():
    return {
        "id": "1001",
        "title": "官方样例",
        "pinned": False,
        "current_message_id": 102,
        "inserted_at": TS,
        "updated_at": TS2,
        "messages": [
            {
                "id": 101,
                "parent_id": None,
                "role": "USER",
                "status": "FINISHED",
                "thinking_enabled": False,
                "search_enabled": False,
                "accumulated_token_usage": 0,
                "inserted_at": TS,
                "fragments": [
                    {
                        "type": "FILE",
                        "files": [
                            {
                                "id": 9001,
                                "file_name": "pixel.png",
                                "file_size": len(PNG),
                                "inserted_at": TS,
                                "export_path": "chat_sessions/1001_files/9001_pixel.png",
                                "is_image": True,
                            }
                        ],
                    },
                    {"type": "REQUEST", "content": "搜索结果里第一个链接讲了什么？"},
                ],
            },
            {
                "id": 102,
                "parent_id": 101,
                "role": "ASSISTANT",
                "status": "FINISHED",
                "thinking_enabled": True,
                "search_enabled": True,
                "accumulated_token_usage": 123,
                "inserted_at": TS,
                "fragments": [
                    {"type": "THINK", "content": "先搜一下再回答。", "elapsed_secs": 1.2},
                    {
                        "type": "TOOL_SEARCH",
                        "queries": ["示例"],
                        "status": "FINISHED",
                        "results": [
                            {
                                "url": "https://example.com/a",
                                "title": "示例 A",
                                "snippet": "这是摘要",
                                "published_at": "2026-10-31",
                            }
                        ],
                    },
                    {"type": "RESPONSE", "content": "它讲了示例内容[citation:1]。"},
                ],
            },
        ],
    }


def session_portable():
    return {
        "id": "2001",
        "title": "Portable 扩展样例",
        "pinned": False,
        "current_message_id": 202,
        "inserted_at": TS,
        "updated_at": TS2,
        "x_deepseek_chatbot": {
            "version": 1,
            "mode_id": "expert",
            "create_model": "deepseek-v4-pro",
            "preset": {"id": "p1", "name": "预设A", "system": "你是A"},
            "genre_id": "novel",
            "temperature": 0.92,
            "memory": "长期记忆示例",
            "pinned": True,
        },
        "messages": [
            {
                "id": 201,
                "parent_id": None,
                "role": "USER",
                "status": "FINISHED",
                "thinking_enabled": False,
                "search_enabled": False,
                "accumulated_token_usage": 0,
                "inserted_at": TS,
                "fragments": [{"type": "REQUEST", "content": "写一段开头"}],
            },
            {
                "id": 202,
                "parent_id": 201,
                "role": "ASSISTANT",
                "status": "FINISHED",
                "thinking_enabled": False,
                "search_enabled": False,
                "accumulated_token_usage": 88,
                "inserted_at": TS,
                "fragments": [{"type": "RESPONSE", "content": "雨停之后，街灯醒了。"}],
            },
        ],
    }


def session_legacy():
    base = session_portable()
    base["id"] = "3001"
    base["title"] = "旧版 v4 扩展"
    base["messages"] = [m for m in base["messages"]]
    for m in base["messages"]:
        m["id"] = m["id"] - 2000 + 3000
        if m["parent_id"] is not None:
            m["parent_id"] = m["parent_id"] - 2000 + 3000
    base["current_message_id"] = 3002
    del base["x_deepseek_chatbot"]
    base["mode_id"] = "create"
    base["create_model"] = "deepseek-flash"
    base["preset_name"] = "旧预设"
    base["preset_system"] = "你是旧预设"
    base["genre_id"] = "poetry"
    base["temperature"] = 0.88
    base["memory"] = "旧版记忆"
    return base


def main():
    os.makedirs(OUT, exist_ok=True)

    write_zip(
        "official-v3-sample.zip",
        [
            ("manifest.json", manifest(3)),
            ("chat_sessions/1001.json", session_official()),
            (
                "chat_session_index.json",
                index(
                    [
                        {
                            "id": "1001",
                            "title": "官方样例",
                            "pinned": False,
                            "message_count": 2,
                            "inserted_at": TS,
                            "updated_at": TS2,
                        }
                    ]
                ),
            ),
            ("chat_sessions/1001_files/9001_pixel.png", PNG),
        ],
    )
    dump(
        os.path.join(OUT, "official-v3-sample.expected.json"),
        {
            "sessions": 1,
            "title": "官方样例",
            "mode_id": "chat",
            "images": 1,
            "message_count": 2,
            "has_tool_blocks": True,
        },
    )

    write_zip(
        "web-portable-v3.zip",
        [
            ("manifest.json", manifest(3)),
            ("chat_sessions/2001.json", session_portable()),
            (
                "chat_session_index.json",
                index(
                    [
                        {
                            "id": "2001",
                            "title": "Portable 扩展样例",
                            "pinned": True,
                            "message_count": 2,
                            "inserted_at": TS,
                            "updated_at": TS2,
                        }
                    ]
                ),
            ),
        ],
    )
    dump(
        os.path.join(OUT, "web-portable-v3.expected.json"),
        {
            "sessions": 1,
            "mode_id": "expert",
            "create_model": "deepseek-v4-pro",
            "preset_name": "预设A",
            "genre_id": "novel",
            "temperature": 0.92,
            "memory": "长期记忆示例",
            "pinned": True,
        },
    )

    write_zip(
        "legacy-v4.zip",
        [
            ("manifest.json", manifest(4)),
            ("chat_sessions/3001.json", session_legacy()),
            (
                "chat_session_index.json",
                index(
                    [
                        {
                            "id": "3001",
                            "title": "旧版 v4 扩展",
                            "pinned": False,
                            "message_count": 2,
                            "inserted_at": TS,
                            "updated_at": TS2,
                        }
                    ]
                ),
            ),
        ],
    )
    dump(
        os.path.join(OUT, "legacy-v4.expected.json"),
        {
            "sessions": 1,
            "mode_id": "create",
            "create_model": "deepseek-flash",
            "preset_name": "旧预设",
            "genre_id": "poetry",
            "temperature": 0.88,
            "memory": "旧版记忆",
        },
    )

    missing_manifest_session = session_official()
    missing_manifest_session["id"] = "4001"
    write_zip(
        "broken-missing-manifest.zip",
        [("chat_sessions/4001.json", missing_manifest_session)],
    )
    dump(
        os.path.join(OUT, "broken-missing-manifest.expected.json"),
        {"error": "archive missing manifest"},
    )

    write_zip("broken-version.zip", [("manifest.json", manifest(9))])
    dump(os.path.join(OUT, "broken-version.expected.json"), {"error": "invalid format version"})

    write_zip(
        "broken-path-traversal.zip",
        [
            ("manifest.json", manifest(3)),
            ("../evil.json", {"id": "evil"}),
        ],
    )
    dump(
        os.path.join(OUT, "broken-path-traversal.expected.json"),
        {"error": "illegal archive path"},
    )

    bad = session_official()
    bad["id"] = "5002"
    write_zip(
        "broken-id-mismatch.zip",
        [
            ("manifest.json", manifest(3)),
            ("chat_sessions/5001.json", bad),
        ],
    )
    dump(
        os.path.join(OUT, "broken-id-mismatch.expected.json"),
        {"error": "session file name does not match id"},
    )

    missing_current = session_official()
    del missing_current["current_message_id"]
    write_zip(
        "broken-missing-current.zip",
        [
            ("manifest.json", manifest(3)),
            ("chat_sessions/6001.json", {**missing_current, "id": "6001"}),
        ],
    )
    dump(
        os.path.join(OUT, "broken-missing-current.expected.json"),
        {"error": "session missing current_message_id"},
    )


if __name__ == "__main__":
    main()