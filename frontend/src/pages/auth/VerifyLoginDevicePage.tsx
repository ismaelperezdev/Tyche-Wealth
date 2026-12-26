import { verifyLoginDevice } from "../../features/auth/api/authApi";
import VerificationPage from "./VerificationPage";

export default function VerifyLoginDevicePage() {
  return (
    <VerificationPage
      tokenStorageKey="tyche.auth.verify-login-device-token"
      title="Confirm this device"
      description="Open and confirm this link in the same browser profile where you started signing in. If this page opened elsewhere, do not confirm it here; open the email link in the original browser profile."
      successMessage="This browser is confirmed. Return to the sign-in tab in this browser and sign in again."
      verify={verifyLoginDevice}
    />
  );
}
