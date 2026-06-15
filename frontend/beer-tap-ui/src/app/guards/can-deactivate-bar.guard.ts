import { CanDeactivateFn } from '@angular/router';
import { inject } from '@angular/core';
import { OpenTapTrackerService } from '../core/services/open-tap-tracker.service';
import { CloseAllTapsService } from '../core/services/close-all-taps.service';

export const canDeactivateBar: CanDeactivateFn<unknown> = async () => {
  const tracker = inject(OpenTapTrackerService);
  const closer = inject(CloseAllTapsService);

  if (tracker.hasOpenTaps()) {
    const userConfirmed = confirm('You have open taps. Close them before leaving?');
    if (userConfirmed) {
      const openTapIds = tracker.getOpenTapIds();
      await closer.closeAllTaps(openTapIds);
    }
  }
  return true;
};
