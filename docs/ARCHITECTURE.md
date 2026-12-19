# Architecture
MainActivity owns the current session and dispatches scan and export to one worker. Scan uses a depth-first NIO visitor. Directory totals propagate to the parent once on exit. Links are skipped. Memory grows with entry count. Profile before choosing a disk-backed index.
