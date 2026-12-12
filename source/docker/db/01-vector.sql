-- Infrastructure only: Hibernate creates application tables before the seed job runs.
-- vector: semantic search; pg_trgm and unaccent: name suggestions and Vietnamese search without accents.
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;
