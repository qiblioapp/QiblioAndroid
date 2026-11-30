"""WSGI entry point: `gunicorn wsgi:app` or `flask --app wsgi <command>`."""
from qiblio_server import create_app

app = create_app()
