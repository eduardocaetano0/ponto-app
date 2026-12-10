-- A escala saiu do painel: cada funcionário passa a ter uma jornada fixa no cadastro.
-- As tabelas turno e escala ficam no banco (nada é apagado), mas o sistema não usa mais.
alter table funcionario add column jornada_entrada time(6);
alter table funcionario add column jornada_saida time(6);
alter table funcionario add column jornada_intervalo_minutos integer;
