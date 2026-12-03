-- Ocorrência não é mais apagada: guarda quem trocou/removeu e o que era antes.
alter table ocorrencia add column historico varchar(2000);
alter table ocorrencia add column removida_por varchar(60);
alter table ocorrencia add column removida_em timestamp(6) with time zone;

-- Banco criado quando a justificativa ainda tinha 255 letras: o ddl-auto=update não aumentava a coluna.
alter table marcacao alter column justificativa set data type varchar(2000);
