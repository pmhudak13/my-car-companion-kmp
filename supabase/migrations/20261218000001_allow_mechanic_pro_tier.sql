-- stripe-webhook and verify-play-purchase write subscription_tier = 'mechanic_pro', but the
-- check only allowed free/premium, so every Mechanic Pro purchase failed to update the profile.
ALTER TABLE public.profiles DROP CONSTRAINT IF EXISTS profiles_subscription_tier_check;
ALTER TABLE public.profiles ADD CONSTRAINT profiles_subscription_tier_check
  CHECK (subscription_tier IN ('free', 'premium', 'mechanic_pro'));
