-- Migración incremental para agregar la columna direccion a usuario (BD Semillitas v2)
-- Ejecutar en MySQL Workbench / DBeaver sobre la instancia existente si schema.sql ya fue aplicado previamente.

USE semillitas;

ALTER TABLE usuario
  ADD COLUMN direccion VARCHAR(200) NULL AFTER email;
