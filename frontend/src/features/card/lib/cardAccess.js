export function needsInitialPinChange(card) {
  return Boolean(
    card.connected && (!card.pin?.created || card.pin.changeRequired),
  );
}

export function canUseCard(card) {
  return Boolean(
    card.connected &&
      card.pin?.created &&
      !card.pin.changeRequired &&
      card.pin.validated &&
      card.pin.tries > 0 &&
      !card.swiping,
  );
}
