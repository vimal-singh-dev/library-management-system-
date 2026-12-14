-- Synthetic Performance Benchmark Dataset Generator (100,000 Titles, 250,000 Copies, 50,000 Members)
-- Run ONLY against a dedicated staging/performance test database, NEVER in production.

DO $$
DECLARE
    v_inst_id UUID;
    v_branch_id UUID;
BEGIN
    SELECT id INTO v_inst_id FROM institutions LIMIT 1;
    SELECT id INTO v_branch_id FROM branches WHERE institution_id = v_inst_id LIMIT 1;

    -- Generate 100,000 bibliographic titles
    INSERT INTO book_titles (id, institution_id, title, subject, dewey_code, resource_type, search_text)
    SELECT gen_random_uuid(), v_inst_id,
           'Enterprise Systems Volume ' || g,
           'Computer Science', '005.' || (g % 99), 'BOOK', 'Benchmark Title ' || g
    FROM generate_series(1, 100000) AS g;

    -- Generate 1 edition per title
    INSERT INTO book_editions (id, title_id, isbn13, publication_year, language)
    SELECT gen_random_uuid(), id, '97899' || lpad((row_number() OVER ())::text, 8, '0'), 2024, 'English'
    FROM book_titles WHERE search_text LIKE 'Benchmark Title%';

    -- Generate 250,000 physical copies (2-3 copies across editions)
    INSERT INTO book_copies (id, institution_id, edition_id, branch_id, accession_number, barcode, qr_code, status)
    SELECT gen_random_uuid(), v_inst_id, e.id, v_branch_id,
           'PERF-' || lpad(g::text, 7, '0'),
           'PERF-' || lpad(g::text, 7, '0'),
           'COPY:PERF-' || lpad(g::text, 7, '0'),
           'AVAILABLE'
    FROM generate_series(1, 250000) AS g
    JOIN LATERAL (
        SELECT id FROM book_editions OFFSET (g % 100000) LIMIT 1
    ) e ON TRUE;
END $$;
