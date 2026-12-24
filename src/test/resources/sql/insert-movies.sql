INSERT INTO movie (id, title, vote_average, vote_count, release_date, revenue, runtime, backdrop_path, budget,
                   homepage, overview, popularity, poster_path, genres, themes)
VALUES (1, 'The Matrix', 8.2, 25000, '1999-03-31', 463517383, 136, '/matrix-backdrop.jpg', 63000000,
        'https://example.com/matrix', 'A hacker learns the truth about reality.', 85.5, '/matrix-poster.jpg',
        '{Action,Science Fiction}', '{dystopia,simulation}');

INSERT INTO movie (id, title, vote_count, release_date, genres)
VALUES (2, 'The Matrix Reloaded', 10000, '2003-05-15', '{Action,Thriller}'),
       (3, 'Matrix Documentary', NULL, '2001-11-20', '{Documentary}'),
       (4, 'Inception', 35000, '2010-07-16', '{Action,Adventure}'),
       (5, '100% Love', 500, '2011-05-06', '{Romance}'),
       (6, '100 Days', 600, '1991-05-10', '{Romance}'),
       (7, 'Undated Movie', 700, NULL, '{Drama}'),
       (8, 'Upcoming Movie', 800, CURRENT_DATE + 30, '{Drama}'),
       (9, 'Newest Movie', 900, CURRENT_DATE - 1, '{Drama}');

-- enough rows to exceed the maximum limit; lower vote counts and older dates than the movies above
INSERT INTO movie (id, title, vote_count, release_date, genres)
SELECT 1000 + n, 'Filler ' || n, n, DATE '1950-01-01' + n, '{Filler}'
FROM generate_series(1, 120) AS n;
