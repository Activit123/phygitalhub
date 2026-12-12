-- Testcontainers pornește ca superuser „test”; aplicația din test rulează ca utilizator obișnuit.
CREATE ROLE phygitalhub_app LOGIN PASSWORD 'app';
GRANT ALL ON SCHEMA public TO phygitalhub_app;
