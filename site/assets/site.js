const menu = document.getElementById('menu');
if (matchMedia('(max-width: 820px)').matches) menu.open = false;

const search = document.getElementById('search'), hits = document.getElementById('hits');
let index;
search.addEventListener('input', async () => {
  index ??= await (await fetch('search.json')).json();
  const words = search.value.toLowerCase().split(/\s+/).filter(Boolean);
  const found = words.length ? index.filter(([text, , page]) => words.every(w => (text + ' ' + page).toLowerCase().includes(w))).slice(0, 12) : [];
  hits.replaceChildren(...found.map(([text, href, page]) => {
    const li = document.createElement('li'), a = document.createElement('a');
    a.href = href;
    a.textContent = text.replace(/\[\[|\]\]/g, '');
    if (page) a.append(Object.assign(document.createElement('small'), {textContent: page}));
    li.append(a);
    return li;
  }));
  if (words.length && !found.length) hits.append(Object.assign(document.createElement('li'), {textContent: hits.dataset.none}));
  hits.hidden = !words.length;
});
search.addEventListener('keydown', e => {
  if (e.key === 'Enter') hits.querySelector('a')?.click();
  if (e.key === 'Escape') { search.value = ''; hits.hidden = true; }
});
document.addEventListener('click', e => { if (!e.target.closest('.find') || e.target.closest('#hits a')) hits.hidden = true; });

const filter = document.getElementById('filter');
filter?.addEventListener('input', () => {
  const words = filter.value.toLowerCase().split(/\s+/).filter(Boolean);
  document.querySelectorAll('.card').forEach(c => { c.hidden = !words.every(w => c.dataset.name.includes(w)); });
});

// The other language opens at the same heading.
const other = document.getElementById('lang');
other.addEventListener('click', () => { other.hash = location.hash; });
