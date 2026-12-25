# Signed-in profile: field editing options (ACC-08)

An authorised, read-only inspection of the first-party profile showed a name and two contact rows. In the observed account the mobile row was explicitly labelled as the sign-in identifier and explained that it could not be changed here; the name and email rows each showed an enabled Edit button. No editor was opened, no field value was recorded, and no account change was attempted. Do not infer every account uses a mobile login.

Home → Profile now has a native “Show editing options” view. It describes only the controls that appear on the current profile. Opening this preview neither reveals the masked contacts nor follows an edit action. Ambiguous markup produces no editing claims. The single, fixed first-party profile GET is fenced by the current signed-in session before and after parsing. Revealed details and the open preview are discarded on revalidation or sign-out. Unit and Compose journeys use invented accounts only.

ACC-08 is Partial, not a working editor. Input validation, recovery, linked-provider behaviour, saving and reading the saved profile remain unverified and are not enabled. The previous accepted build, private video playback, gift flow and all account data are unchanged by this feature. QA branch only; no release or device installation requested.
