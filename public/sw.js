self.addEventListener('push', (event) => {
  let data;
  try {
    data = event.data?.json();
  } catch {
    return;
  }
  if (!data?.title || !/^\d+$/.test(data.id)) return;

  event.waitUntil(self.registration.showNotification(data.title, {
    body: data.body,
    icon: '/icon.png',
    tag: 'scholarship-' + data.id,
    data: { id: data.id },
  }));
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const id = event.notification.data?.id;
  if (!/^\d+$/.test(id)) return;
  const url = new URL('/?notice=' + id, self.location.origin).href;

  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    const existing = windows.find((client) => client.url === url);
    if (existing) return existing.focus();
    return self.clients.openWindow(url);
  })());
});
