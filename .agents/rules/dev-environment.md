# Rule: Python environment

Whenever Python is needed or executed in this repo, always use Miniconda and
activate the environment with:

```
conda activate localpython
```

Don't use the system Python, a bare `venv`, or any other interpreter for
Python work here — scripts under `scripts/` assume this environment.
