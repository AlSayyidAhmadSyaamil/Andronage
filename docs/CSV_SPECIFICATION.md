# Report format
UTF-8 BOM, comma delimiter, quoted cells, doubled quotes, CRLF. Risky formula prefixes are guarded with an apostrophe, so exported names may differ from originals. Use text import in spreadsheets.

- files.csv lists regular file paths, logical bytes, extension, category, UTC modification time and root.
- folders.csv includes the root, direct and recursive metrics and known partial results. Never sum recursive totals across levels.
- categories.csv and extensions.csv independently group regular files.
- summary.csv reports the root, start time, counts, known bytes and observed issues.
- errors.csv lists skipped paths and reasons.

Sum SizeBytes in files.csv once. Hard-link aliases can count separately. Hidden areas and concurrent file changes limit coverage. A standalone files.csv omits scan status. Use ZIP for analysis requiring coverage details.
