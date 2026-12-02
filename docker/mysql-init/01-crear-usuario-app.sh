#!/bin/bash
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<EOF
CREATE USER 'agenciaproyecta_app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
GRANT SELECT, INSERT, UPDATE, DELETE ON agenciaproyecta.* TO 'agenciaproyecta_app'@'%';
FLUSH PRIVILEGES;
EOF
