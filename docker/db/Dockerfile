# MySQL that fills the four TBC databases on the first start with an empty volume.
FROM mysql:8.4
COPY install.sh /docker-entrypoint-initdb.d/10-tbc.sh
COPY set-realm.sh /usr/local/bin/set-realm
RUN sed -i 's/\r$//' /docker-entrypoint-initdb.d/10-tbc.sh /usr/local/bin/set-realm \
 && chmod 755 /docker-entrypoint-initdb.d/10-tbc.sh /usr/local/bin/set-realm
# install.sh writes the marker last, so a half-filled database never counts as healthy.
HEALTHCHECK --interval=5s --timeout=5s --start-period=60m \
    CMD test -f /var/lib/mysql/tbc-installed && mysqladmin ping -h 127.0.0.1 --silent
