-- V16: precios del catálogo impreso (volante "Perfumes femeninos / masculinos").
-- Cada perfume tiene el precio de su panel: "Antes" queda como precio de lista y "Ahora" como
-- precio de oferta (descuento entero + precio_oferta con la misma regla de redondeo del backend
-- y del frontend: max(9990, round(precio*(1-d/100)/1000)*1000-10)).
--   Panel 1:       antes 29.990 -> ahora 19.990 (33 %)
--   Panel 2:       antes 39.990 -> ahora 24.990 (38 %)
--   Panel Premium: antes 49.990 -> ahora 29.990 (40 %)
-- El cruce es por `codigo` (genero y nombre verificados a mano). Los perfumes que no aparecen en el
-- catálogo, o que están repetidos / ambiguos en la base, NO se tocan (ver informe).

-- FEMENINO · Panel 1 (19.990)
-- PERF-041 Amor Amor, PERF-045 Sweet Like Candy, PERF-078 Big Pony 1, PERF-062 Big Pony 2, PERF-079 Big Pony 3, PERF-073 Fantasy Twist, PERF-042 Fantasy Midnight, PERF-046 Armani Code, PERF-077 Someday, PERF-051 D&G Queen, PERF-083 Aquamarine, PERF-059 Anais Anais, PERF-081 Be Delicious
UPDATE perfume SET precio = 29990.00, descuento = 33, precio_oferta = 19990.00 WHERE codigo IN ('PERF-041', 'PERF-045', 'PERF-078', 'PERF-062', 'PERF-079', 'PERF-073', 'PERF-042', 'PERF-046', 'PERF-077', 'PERF-051', 'PERF-083', 'PERF-059', 'PERF-081');

-- FEMENINO · Panel 2 (24.990)
-- PERF-044 Olympea, PERF-052 Si Passione, PERF-047 Classique, PERF-053 Poison, PERF-048 Tresor, PERF-049 Tresor Midnight, PERF-054 Nina, PERF-057 Acqua di Gioia, PERF-055 CH Clasico, PERF-069 Halloween Red, PERF-082 Halloween Blue, PERF-075 Can Can, PERF-050 La Vida es Bella, PERF-074 Paris (Paris Hilton), PERF-072 Fantasy, PERF-080 Ralph, PERF-056 212 VIP, PERF-071 Ari, PERF-084 Light Blue, PERF-085 Calvin Klein One, PERF-058 J'adore
UPDATE perfume SET precio = 39990.00, descuento = 38, precio_oferta = 24990.00 WHERE codigo IN ('PERF-044', 'PERF-052', 'PERF-047', 'PERF-053', 'PERF-048', 'PERF-049', 'PERF-054', 'PERF-057', 'PERF-055', 'PERF-069', 'PERF-082', 'PERF-075', 'PERF-050', 'PERF-074', 'PERF-072', 'PERF-080', 'PERF-056', 'PERF-071', 'PERF-084', 'PERF-085', 'PERF-058');

-- FEMENINO · Panel Premium (29.990)
-- PERF-089 Taco Rojo, PERF-088 Taco Negro, PERF-086 Taco Azul, PERF-091 Taco Morado, PERF-090 Taco Rosado, PERF-092 Toy 2 Bubblegum
UPDATE perfume SET precio = 49990.00, descuento = 40, precio_oferta = 29990.00 WHERE codigo IN ('PERF-089', 'PERF-088', 'PERF-086', 'PERF-091', 'PERF-090', 'PERF-092');

-- MASCULINO · Panel 1 (19.990)
-- PERF-015 Swiss Army, PERF-034 Tommy, PERF-030 Big Pony 1, PERF-026 Big Pony 2, PERF-013 Big Pony 3, PERF-006 Big Pony 4, PERF-003 CH, PERF-009 D&G Intenso, PERF-027 Angel
UPDATE perfume SET precio = 29990.00, descuento = 33, precio_oferta = 19990.00 WHERE codigo IN ('PERF-015', 'PERF-034', 'PERF-030', 'PERF-026', 'PERF-013', 'PERF-006', 'PERF-003', 'PERF-009', 'PERF-027');

-- MASCULINO · Panel 2 (24.990)
-- PERF-004 One Million, PERF-024 Polo Red, PERF-035 Acqua di Gio, PERF-017 Acqua di Gio Black, PERF-023 Polo Clasico, PERF-010 Polo Black, PERF-005 Ombre Nomade, PERF-002 212 Sexy, PERF-001 212 Black, PERF-012 212 Men, PERF-033 Lacoste White, PERF-021 Ted Lapidus, PERF-007 Hugo Red, PERF-032 Light Blue, PERF-019 Farenheit, PERF-011 Black XS, PERF-036 Calvin Klein One, PERF-022 Paco Clasico
UPDATE perfume SET precio = 39990.00, descuento = 38, precio_oferta = 24990.00 WHERE codigo IN ('PERF-004', 'PERF-024', 'PERF-035', 'PERF-017', 'PERF-023', 'PERF-010', 'PERF-005', 'PERF-002', 'PERF-001', 'PERF-012', 'PERF-033', 'PERF-021', 'PERF-007', 'PERF-032', 'PERF-019', 'PERF-011', 'PERF-036', 'PERF-022');

-- MASCULINO · Panel Premium (29.990)
-- PERF-038 Bad Boy, PERF-037 Phantom
UPDATE perfume SET precio = 49990.00, descuento = 40, precio_oferta = 29990.00 WHERE codigo IN ('PERF-038', 'PERF-037');
