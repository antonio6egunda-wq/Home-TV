package com.editio.home;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

/** Adapter da grelha da gaveta de aplicações. Também contém a lógica de desenho dos "tiles". */
final class AppAdapter extends BaseAdapter {

    private final AppRepository repo;
    private final LayoutInflater inflater;

    AppAdapter(Context context, AppRepository repo) {
        this.repo = repo;
        this.inflater = LayoutInflater.from(context);
    }

    @Override
    public int getCount() {
        return repo.getAllApps().size();
    }

    @Override
    public AppEntry getItem(int position) {
        return repo.getAllApps().get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = inflater.inflate(R.layout.item_tile, parent, false);
            attachFocusScale(view);
        }
        bindTile(view, getItem(position));
        return view;
    }

    /** Preenche um tile (dock ou gaveta). app == null mostra o "+" de slot vazio. */
    static void bindTile(View tile, AppEntry app) {
        ImageView image = tile.findViewById(R.id.tileImage);
        TextView label = tile.findViewById(R.id.tileLabel);
        TextView plus = tile.findViewById(R.id.tilePlus);

        if (app == null) {
            image.setImageDrawable(null);
            label.setVisibility(View.GONE);
            plus.setVisibility(View.VISIBLE);
            tile.setContentDescription("Adicionar favorito");
            return;
        }

        plus.setVisibility(View.GONE);
        label.setVisibility(View.VISIBLE);
        label.setText(app.label);
        if (app.banner != null) {
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageDrawable(app.banner);
        } else {
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            image.setImageDrawable(app.icon);
        }
        tile.setContentDescription(app.label);
    }

    /** Aumenta ligeiramente o tile quando tem foco (D-pad). */
    static void attachFocusScale(View view) {
        view.setOnFocusChangeListener((v, hasFocus) -> {
            float scale = hasFocus ? 1.06f : 1f;
            v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
        });
    }
}
