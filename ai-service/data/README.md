# Local data workspace

Raw RSS exports, transaction-derived price series, labeled corpora, processed datasets, and training outputs belong under this directory only while running local/CI data jobs. They are intentionally excluded from Git because they are large, reproducible, and may have separate usage terms.

Generate fresh inputs with the CLI commands documented in the service README. Keep only schemas and generation code in source control; store shared datasets in an approved data/artifact store.
