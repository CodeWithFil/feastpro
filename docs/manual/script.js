// Adds a copy button to every command block. The page stays fully readable without it.
if (navigator.clipboard) {
  for (const block of document.querySelectorAll('pre')) {
    const command = block.querySelector('code').textContent;
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'copy';
    button.textContent = 'Copia';
    button.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(command);
        button.textContent = 'Copiato';
      } catch {
        button.textContent = 'Copia non riuscita';
      }
      setTimeout(() => { button.textContent = 'Copia'; }, 2000);
    });
    block.append(button);
  }
}
