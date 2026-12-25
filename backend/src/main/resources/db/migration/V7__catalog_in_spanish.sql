-- The catalog in Spanish (D-029). The first texts are the English ones. NOT NULL is the rule: nothing is sold with a
-- text missing in one of the store's languages. A product's name is its maker's, the same in both.

ALTER TABLE categories ADD COLUMN name_es VARCHAR(100);
ALTER TABLE products ADD COLUMN description_es VARCHAR(1000);
ALTER TABLE product_specs
    ADD COLUMN name_es       VARCHAR(100),
    ADD COLUMN spec_value_es VARCHAR(200);

UPDATE categories c SET name_es = t.name_es
FROM (VALUES
    ('processors',     'Procesadores'),
    ('graphics-cards', 'Placas de video'),
    ('motherboards',   'Motherboards'),
    ('memory',         'Memorias'),
    ('storage',        'Almacenamiento'),
    ('power-supplies', 'Fuentes'),
    ('cases',          'Gabinetes'),
    ('cooling',        'Refrigeración')
) AS t (slug, name_es)
WHERE c.slug = t.slug;

UPDATE products p SET description_es = t.description_es
FROM (VALUES
    -- Processors
    ('amd-ryzen-7-9800x3d',
     'Ocho núcleos Zen 5 con 3D V-Cache: el procesador más rápido para juegos en el socket AM5.'),
    ('amd-ryzen-5-9600x',
     'Seis núcleos Zen 5 con 65 W: un comienzo fresco y eficiente para una PC AM5.'),
    ('intel-core-ultra-7-265k',
     'Veinte núcleos para juegos y creación de contenido en el socket LGA 1851, desbloqueado para overclocking.'),
    ('intel-core-i5-14400f',
     'Diez núcleos en LGA 1700 para una PC gamer económica. Necesita una placa de video.'),
    -- Graphics cards
    ('asus-prime-geforce-rtx-5070-12g',
     'Gráficos Blackwell con DLSS 4 para jugar en 1440p, en una placa de 2,5 slots con tres ventiladores.'),
    ('msi-geforce-rtx-5060-ti-16g-ventus-2x',
     'Dieciséis gigabytes de GDDR7 en una placa compacta de dos ventiladores, para 1080p y 1440p.'),
    ('sapphire-pulse-radeon-rx-9070-xt-16gb',
     'RDNA 4 con FSR 4 para 1440p con alta tasa de refresco y un primer paso en 4K.'),
    ('gigabyte-radeon-rx-9060-xt-gaming-oc-16g',
     'Una placa RDNA 4 con overclocking de fábrica y dieciséis gigabytes, para 1080p en calidad alta.'),
    -- Motherboards
    ('asus-tuf-gaming-b650-plus-wifi',
     'Una motherboard ATX resistente para Ryzen 7000 y 9000, con almacenamiento PCIe 5.0 y Wi-Fi 6.'),
    ('msi-mag-b850-tomahawk-wifi',
     'Una motherboard ATX para AM5 con una alimentación sólida, Ethernet de 5 Gb y Wi-Fi 7.'),
    ('gigabyte-b760m-ds3h-ddr4',
     'Una motherboard Micro-ATX para procesadores Intel de 12.ª a 14.ª generación que aprovecha memorias DDR4.'),
    ('asrock-z890-pro-rs',
     'Una motherboard ATX para procesadores Core Ultra 200S, con conectores listos para Thunderbolt 4 y DDR5.'),
    -- Memory
    ('kingston-fury-beast-32gb-ddr5-6000',
     'Un kit DDR5 a la velocidad que mejor les va a los procesadores AM5, con perfiles AMD EXPO e Intel XMP.'),
    ('corsair-vengeance-32gb-ddr5-6400',
     'Un kit DDR5 de perfil bajo que entra debajo de los coolers altos.'),
    ('gskill-ripjaws-v-16gb-ddr4-3200',
     'Un kit DDR4 confiable para una actualización o una PC económica.'),
    ('crucial-pro-64gb-ddr5-5600',
     'Sesenta y cuatro gigabytes para edición, máquinas virtuales y muchas tareas a la vez.'),
    -- Storage
    ('samsung-990-pro-2tb',
     'Una de las unidades NVMe PCIe 4.0 más rápidas, para juegos y proyectos grandes.'),
    ('wd-black-sn850x-1tb',
     'Una unidad NVMe PCIe 4.0 pensada para que los juegos carguen más rápido.'),
    ('kingston-nv3-1tb',
     'Una unidad NVMe PCIe 4.0 accesible para el sistema y los programas de todos los días.'),
    ('seagate-barracuda-2tb',
     'Un disco rígido de 3,5 pulgadas para copias de seguridad, fotos y una biblioteca de juegos grande.'),
    -- Power supplies
    ('corsair-rm850e',
     'Una fuente de 850 W silenciosa y totalmente modular, con cable 12V-2x6 nativo para las placas de video nuevas.'),
    ('seasonic-focus-gx-750',
     'Una fuente de 750 W totalmente modular con diez años de garantía.'),
    ('cooler-master-mwe-650-bronze-v3',
     'Una fuente de 650 W para PC económicas y de gama media.'),
    ('be-quiet-pure-power-12-m-1000w',
     'Una fuente modular de 1000 W con margen para las placas de video más exigentes.'),
    -- Cases
    ('lian-li-lancool-216',
     'Un gabinete mid tower diseñado para el flujo de aire, con dos ventiladores de 160 mm al frente.'),
    ('nzxt-h5-flow-2024',
     'Un gabinete ATX compacto con frente perforado y los cables bien ordenados.'),
    ('corsair-4000d-airflow',
     'Un gabinete mid tower muy elegido, en el que es fácil armar la PC.'),
    ('fractal-design-north',
     'Un gabinete mid tower con frente de nogal y laterales de malla.'),
    -- Cooling
    ('noctua-nh-d15-g2',
     'Un cooler de aire de doble torre con dos ventiladores de 140 mm, silencioso con cualquier procesador.'),
    ('thermalright-peerless-assassin-120-se',
     'Un cooler de doble torre que rinde muy por encima de su precio.'),
    ('arctic-liquid-freezer-iii-360',
     'Una refrigeración líquida todo en uno de 360 mm para procesadores de gama alta.'),
    ('deepcool-ak400',
     'Un cooler de una torre para procesadores de seis y ocho núcleos.')
) AS t (slug, description_es)
WHERE p.slug = t.slug;

UPDATE product_specs s SET name_es = t.name_es
FROM (VALUES
    ('Cables',                   'Cables'),
    ('Cache',                    'Caché'),
    ('Capacity',                 'Capacidad'),
    ('Chipset',                  'Chipset'),
    ('Clock',                    'Frecuencia'),
    ('Cores',                    'Núcleos'),
    ('Efficiency',               'Eficiencia'),
    ('Endurance',                'Durabilidad'),
    ('Fans',                     'Ventiladores'),
    ('Fans included',            'Ventiladores incluidos'),
    ('Form factor',              'Formato'),
    ('GPU',                      'GPU'),
    ('Graphics',                 'Gráficos integrados'),
    ('Graphics card length',     'Largo de la placa de video'),
    ('Height',                   'Altura'),
    ('Interface',                'Interfaz'),
    ('Memory',                   'Memoria'),
    ('Motherboards',             'Motherboards'),
    ('Networking',               'Red'),
    ('Power',                    'Consumo'),
    ('Profiles',                 'Perfiles'),
    ('Radiator',                 'Radiador'),
    ('Recommended power supply', 'Fuente recomendada'),
    ('Socket',                   'Socket'),
    ('Sockets',                  'Sockets'),
    ('Speed',                    'Velocidad'),
    ('Standard',                 'Estándar'),
    ('Type',                     'Tipo'),
    ('Warranty',                 'Garantía')
) AS t (name, name_es)
WHERE s.name = t.name;

-- What a processor uses, a power supply gives.
UPDATE product_specs s SET name_es = 'Potencia'
FROM products p JOIN categories c ON c.id = p.category_id
WHERE s.product_id = p.id AND s.name = 'Power' AND c.slug = 'power-supplies';

-- Most values are figures and standards, the same in both languages. These have words.
UPDATE product_specs SET spec_value_es = spec_value;
UPDATE product_specs s SET spec_value_es = t.spec_value_es
FROM (VALUES
    ('8 cores / 16 threads',              '8 núcleos / 16 hilos'),
    ('6 cores / 12 threads',              '6 núcleos / 12 hilos'),
    ('10 cores (6 P + 4 E) / 16 threads', '10 núcleos (6 P + 4 E) / 16 hilos'),
    ('20 cores (8 P + 12 E) / 20 threads', '20 núcleos (8 P + 12 E) / 20 hilos'),
    ('3.9 GHz, up to 5.4 GHz',            '3.9 GHz, hasta 5.4 GHz'),
    ('4.7 GHz, up to 5.2 GHz',            '4.7 GHz, hasta 5.2 GHz'),
    ('Up to 4.7 GHz',                     'Hasta 4.7 GHz'),
    ('Up to 5.5 GHz',                     'Hasta 5.5 GHz'),
    ('None',                              'No tiene'),
    ('6000 MB/s read, 4000 MB/s write',   '6000 MB/s de lectura, 4000 MB/s de escritura'),
    ('7300 MB/s read, 6300 MB/s write',   '7300 MB/s de lectura, 6300 MB/s de escritura'),
    ('7450 MB/s read, 6900 MB/s write',   '7450 MB/s de lectura, 6900 MB/s de escritura'),
    ('7200 rpm, up to 220 MB/s',          '7200 rpm, hasta 220 MB/s'),
    ('SATA 6 Gb/s, 3.5 inch',             'SATA 6 Gb/s, 3.5 pulgadas'),
    ('Fixed',                             'Fijos'),
    ('Fully modular',                     'Totalmente modulares'),
    ('Fully modular, 12V-2x6',            'Totalmente modulares, 12V-2x6'),
    ('10 years',                          '10 años'),
    ('Mid tower',                         'Mid tower (torre media)'),
    ('2 x 160 mm front, 1 x 140 mm rear', '2 x 160 mm al frente, 1 x 140 mm atrás'),
    ('Up to 355 mm',                      'Hasta 355 mm'),
    ('Up to 360 mm',                      'Hasta 360 mm'),
    ('Up to 365 mm',                      'Hasta 365 mm'),
    ('Up to 392 mm',                      'Hasta 392 mm'),
    ('Dual-tower air cooler',             'Cooler de aire de doble torre'),
    ('Single-tower air cooler',           'Cooler de aire de una torre'),
    ('All-in-one liquid cooler',          'Refrigeración líquida todo en uno')
) AS t (spec_value, spec_value_es)
WHERE s.spec_value = t.spec_value;

ALTER TABLE categories ALTER COLUMN name_es SET NOT NULL;
ALTER TABLE products ALTER COLUMN description_es SET NOT NULL;
ALTER TABLE product_specs
    ALTER COLUMN name_es SET NOT NULL,
    ALTER COLUMN spec_value_es SET NOT NULL;
