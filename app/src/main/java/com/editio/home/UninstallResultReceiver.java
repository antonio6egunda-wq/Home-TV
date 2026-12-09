package com.editio.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Recebe o resultado de PackageInstaller.uninstall. */
public class UninstallResultReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        switch (status) {
            case PackageInstaller.STATUS_SUCCESS:
                Toast.makeText(context, "Aplicação desinstalada", Toast.LENGTH_SHORT).show();
                break;
            case PackageInstaller.STATUS_PENDING_USER_ACTION:
                // Sem permissão de sistema o Android pede confirmação ao utilizador
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(confirm);
                }
                break;
            default:
                String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(context, "Não foi possível desinstalar: " + message, Toast.LENGTH_LONG).show();
                break;
        }
    }
}
