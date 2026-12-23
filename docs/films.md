# EasyTicket film catalog

Each film has two demonstration shows per city. Showtimes, venues, prices and availability are fictional. The film illustrations are original EasyTicket artwork. This is a curated selection of past releases, with no connection to a cinema ticketing feed.

| Title | Year | Language | Minutes | Reference |
|---|---|---|---:|---|
| Kantara | 2022 | Kannada | 150 | [Bengaluru International Film Festival](https://filmfestival.biffes.org/frontend/images/widget/14th%20Biffes%20Book%20Final%2019th%20March%202023.pdf#page=20) |
| K.G.F: Chapter 2 | 2022 | Kannada | 169 | [CBFC, rounded to nearest minute](https://cbfcindia.gov.in/cbfcAdmin/search-result.php?recid=Q0EwMjA2MDMyMDIyMDAwMjQ%3D) |
| 777 Charlie | 2022 | Kannada | 164 | [Australian Classification](https://www.classification.gov.au/titles/777-charlie) |
| RRR | 2022 | Telugu | 184 | [ZEE5 edition](https://www.zee5.com/movies/details/rrr/0-0-1z5145092) |
| 3 Idiots | 2009 | Hindi | 170 | [WIPO Festival of Indian Film](https://www.wipo.int/export/sites/www/about-wipo/en/docs/indian_film_brochure.pdf#page=11) |
| Vikram | 2022 | Tamil | 173 | [MovieCrow](https://www.moviecrow.com/news/30562/vikram-plot-censor-runtime-kamal-haasan-vjs-fahadh) |

Running times vary by cut. The demo uses the listed edition to calculate each end time. To update the selection, edit FILMS in Fixtures.java, add matching numeric SVGs under frontend/public/art and run `node tests/art.mjs 10` from frontend to regenerate the PDF assets.
