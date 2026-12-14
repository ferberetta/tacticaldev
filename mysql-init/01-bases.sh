#!/bin/sh
# Se ejecuta solo la primera vez que se crea el volumen de MySQL.
# Crea las tres bases y da permisos al usuario de la aplicacion (DB_USER),
# que no es root.
set -e
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS equiposdb  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS visitasdb  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS usuariosdb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON equiposdb.*  TO '$MYSQL_USER'@'%';
GRANT ALL PRIVILEGES ON visitasdb.*  TO '$MYSQL_USER'@'%';
GRANT ALL PRIVILEGES ON usuariosdb.* TO '$MYSQL_USER'@'%';
FLUSH PRIVILEGES;
SQL
