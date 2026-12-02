INSERT INTO tipos_prestamo(nombre,tasa_interes) SELECT 'LIBRE_INVERSION',0.0150 WHERE NOT EXISTS (SELECT 1 FROM tipos_prestamo WHERE nombre='LIBRE_INVERSION');
