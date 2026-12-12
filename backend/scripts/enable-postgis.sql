-- Run after installing PostGIS on an existing PostgreSQL server that previously used the fallback.
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE INDEX IF NOT EXISTS idx_announcements_approx_geography ON announcements USING GIST
  ((ST_SetSRID(ST_MakePoint(approx_longitude::double precision, approx_latitude::double precision), 4326)::geography));
