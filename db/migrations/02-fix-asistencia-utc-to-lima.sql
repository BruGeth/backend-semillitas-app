-- Corrección puntual y reversible para los 3 registros de asistencia de prueba del 2026-12-03
-- que fueron guardados en UTC (+5h) antes de fijar America/Lima en el backend.
-- Ejecutar una sola vez en MySQL Workbench / DBeaver sobre la instancia de Aiven.

USE semillitas;

-- Verificar antes del cambio:
SELECT id, nino_id, fecha, hora, estado
FROM asistencia
WHERE fecha = '2026-12-03' AND id IN (1, 2, 3) AND hora >= '22:00:00';

-- Ajustar de UTC a America/Lima (-5 horas) únicamente esos 3 registros de prueba:
UPDATE asistencia
SET hora = SUBTIME(hora, '05:00:00')
WHERE fecha = '2026-12-03'
  AND id IN (1, 2, 3)
  AND hora >= '22:00:00';

-- Plan de reversión (si fuera necesario restaurar):
-- UPDATE asistencia SET hora = ADDTIME(hora, '05:00:00')
-- WHERE fecha = '2026-12-03' AND id IN (1, 2, 3) AND hora BETWEEN '17:00:00' AND '18:00:00';
