-- Demo repricing only: 50 old denars become 1 USD, not a market exchange rate.
-- Tutor prices use the application's single currency; existing prices are in denars.
update tutor_subjects
set price = round(price / 50, 2);

-- Keep existing USD payments unchanged and reprice the former denar payments once.
update payments
set amount = round(amount::numeric / 50, 2),
    currency = 'USD'
where upper(trim(currency)) = 'MKD';
