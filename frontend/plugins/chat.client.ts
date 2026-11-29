// keeps the unread counter of the menu current and follows sign-in and sign-out.
export default defineNuxtPlugin(() => {
  const { user } = useAuth();
  const chat = useChat();
  watch(
    () => user.value?.id,
    (id) => {
      if (!id) void chat.disconnect();
      // the chat page shows the problem; the menu simply has no counter
      else chat.connect().catch(() => undefined);
    },
    { immediate: true }
  );
});
