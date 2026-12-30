#pragma once
#include <string>

enum class DbcTableKind { Monster = 0, Magic = 1 };

// Opens DBF and its optional DBT memo sidecar in read-only mode.
std::string LoadDbcTableJson(const std::string& dbPath, DbcTableKind kind);
