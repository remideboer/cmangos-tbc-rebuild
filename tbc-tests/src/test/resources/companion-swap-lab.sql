-- Disposable H2 only. AuthSessionTest schema plus World.setRealmOffline's realmbuilds.
CREATE TABLE account (
  id INT PRIMARY KEY, username VARCHAR(32), sessionkey VARCHAR(80) DEFAULT '',
  v VARCHAR(80), s VARCHAR(80), locked INT DEFAULT 0, lockedIp VARCHAR(32),
  gmlevel INT DEFAULT 0, expansion INT DEFAULT 1, token VARCHAR(32),
  os VARCHAR(8), platform VARCHAR(8)
);
CREATE TABLE account_banned (account_id INT, active INT, banned_at INT, expires_at INT);
CREATE TABLE ip_banned (ip VARCHAR(32), banned_at INT, expires_at INT);
CREATE TABLE account_logons (accountId INT, ip VARCHAR(32), loginTime TIMESTAMP, loginSource INT);
CREATE TABLE realmlist (
  id INT, name VARCHAR(32), address VARCHAR(32), port INT, icon INT, realmflags INT,
  timezone INT, allowedSecurityLevel INT, population FLOAT, realmbuilds VARCHAR(32)
);
CREATE TABLE realmcharacters (realmid INT, acctid INT, numchars INT);
INSERT INTO realmlist VALUES (1, 'Swap Lab', '127.0.0.1', 0, 0, 0, 1, 0, 0, '8606');
INSERT INTO realmcharacters VALUES (1, 1, 2);
