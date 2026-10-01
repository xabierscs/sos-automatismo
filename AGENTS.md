<!-- CODEGRAPH_START -->
## CodeGraph

This project has a CodeGraph MCP server (`codegraph_*` tools) configured. CodeGraph is a tree-sitter-parsed knowledge graph of every symbol, edge, and file. Reads are sub-millisecond and return structural information grep cannot.

### When to prefer codegraph over native search

Use codegraph for **structural** questions: what calls what, what would break, where X is defined, or what X's signature is. Use native grep/read only for **literal text** queries (string contents, comments, log messages) or after you already have a specific file open.

| Question | Tool |
|---|---|
| "Where is X defined?" / "Find symbol named X" | `codegraph_search` |
| "What calls function Y?" | `codegraph_callers` |
| "What does Y call?" | `codegraph_callees` |
| "How does X reach/become Y?" | `codegraph_trace` |
| "What would break if I changed Z?" | `codegraph_impact` |
| "Show me Y's signature / source / docstring" | `codegraph_node` |
| "Give me focused context for a task/area" | `codegraph_context` |
| "See several related symbols' source at once" | `codegraph_explore` |
| "What files exist under path/" | `codegraph_files` |
| "Is the index healthy?" | `codegraph_status` |

### Rules of thumb

- Answer architecture questions directly with `codegraph_context`, followed by one `codegraph_explore` for relevant source.
- For a specific flow, start with `codegraph_trace`, then use one `codegraph_explore` for the bodies.
- Trust CodeGraph AST results; do not re-verify them with grep.
- Do not grep first when looking up a symbol by name.
- Do not loop over `codegraph_node`; use one `codegraph_explore` for several symbols.
- If a response reports stale files, read only those files directly. Files not listed as stale remain authoritative.

### If `.codegraph/` doesn't exist

Ask the user before running `codegraph init -i` to build the index.
<!-- CODEGRAPH_END -->
