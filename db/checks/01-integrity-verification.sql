-- Verificación NO destructiva de integridad referencial y operativa (MySQL / Aiven)
-- Ejecutar en modo lectura en MySQL Workbench contra la base de datos `semillitas`.
-- Todos los SELECT deben devolver 0 filas en estado saludable.

USE semillitas;

-- 1. Matrículas huérfanas (sin niño existente)
SELECT m.id, m.codigo, m.nino_id
FROM matricula m
LEFT JOIN nino n ON n.id = m.nino_id
WHERE n.id IS NULL;

-- 2. Niños con apoderado inexistente o con rol distinto de PADRE
SELECT n.id, n.dni, n.nombres, n.apoderado_id, r.nombre AS rol_actual
FROM nino n
LEFT JOIN usuario u ON u.id = n.apoderado_id
LEFT JOIN rol r ON r.id = u.rol_id
WHERE u.id IS NULL OR r.nombre <> 'PADRE';

-- 3. Niños asignados a un salón inexistente
SELECT n.id, n.dni, n.salon_id
FROM nino n
LEFT JOIN salon s ON s.id = n.salon_id
WHERE n.salon_id IS NOT NULL AND s.id IS NULL;

-- 4. Salones que exceden su capacidad máxima
SELECT s.id, s.nombre, s.turno, s.capacidad, COUNT(n.id) AS matriculados
FROM salon s
LEFT JOIN nino n ON n.salon_id = s.id
GROUP BY s.id, s.nombre, s.turno, s.capacidad
HAVING COUNT(n.id) > s.capacidad;

-- 5. Salones con docente asignado inválido o sin rol DOCENTE
SELECT s.id, s.nombre, s.docente_id, r.nombre AS rol_actual
FROM salon s
JOIN usuario u ON u.id = s.docente_id
JOIN rol r ON r.id = u.rol_id
WHERE r.nombre <> 'DOCENTE';

-- 6. Registros duplicados de asistencia diaria por niño y fecha
SELECT a.nino_id, a.fecha, COUNT(*) AS repeticiones
FROM asistencia a
GROUP BY a.nino_id, a.fecha
HAVING COUNT(*) > 1;

-- 7. Matrículas duplicadas por niño y año
SELECT m.nino_id, m.anio, COUNT(*) AS repeticiones
FROM matricula m
GROUP BY m.nino_id, m.anio
HAVING COUNT(*) > 1;

-- 8. Resumen operativo rápido (solo informativo)
SELECT
  (SELECT COUNT(*) FROM usuario WHERE activo = 1) AS usuarios_activos,
  (SELECT COUNT(*) FROM salon) AS total_salones,
  (SELECT COUNT(*) FROM nino) AS total_ninos,
  (SELECT COUNT(*) FROM matricula) AS total_matriculas,
  (SELECT COUNT(*) FROM asistencia) AS total_asistencias,
  (SELECT COUNT(*) FROM evaluacion) AS total_evaluaciones,
  (SELECT COUNT(*) FROM control_salud) AS total_controles_salud;
