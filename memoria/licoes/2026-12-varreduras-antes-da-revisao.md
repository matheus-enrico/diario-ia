# Rodar as varreduras antes de pedir a revisão

- **Erro:** na #4, QA, REVIEW e SEC aprovaram, e só depois o Semgrep barrou o código. O conserto pediu os três de novo.
- **Causa:** `scripts/varreduras.sh` só rodava depois das aprovações.
- **Como evitar:** o MAESTRO roda `scripts/varreduras.sh` junto de `scripts/qualidade.sh`, antes da revisão. Leva poucos segundos.

Ver [[tarefas/4-iniciar-com-seguranca]].
