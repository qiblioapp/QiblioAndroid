FROM python:3.13-slim

ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 QIBLIO_DATA_DIR=/data
WORKDIR /app

# Fixed numeric IDs so that files mounted from the host (e.g. secrets/) can be given to this user:
#   sudo chown 10001:10001 secrets/play-service-account.json && sudo chmod 400 secrets/play-service-account.json
RUN groupadd --gid 10001 qiblio \
    && useradd --uid 10001 --gid qiblio --home-dir /app --no-create-home --shell /usr/sbin/nologin qiblio \
    && mkdir -p /data && chown qiblio:qiblio /data

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY qiblio_server ./qiblio_server
COPY wsgi.py .

USER qiblio
VOLUME ["/data"]
EXPOSE 8000
HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD python -c "import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://127.0.0.1:8000/healthz', timeout=4).status == 200 else 1)"
# Access log without client IP, query string, referrer or user agent: the privacy policy says the server does not
# store IP addresses, and query strings can carry short-lived signed links (Mevlid audio).
CMD ["gunicorn", "--bind", "0.0.0.0:8000", "--workers", "2", "--threads", "4", "--access-logfile", "-", "--access-logformat", "%(t)s \"%(m)s %(U)s\" %(s)s %(b)s %(L)s", "wsgi:app"]
