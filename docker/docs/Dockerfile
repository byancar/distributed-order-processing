FROM python:3.12-slim
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
ENV HOME=/tmp
USER 1000:1000
