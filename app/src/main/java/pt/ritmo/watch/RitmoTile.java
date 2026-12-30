package pt.ritmo.watch;

import androidx.wear.tiles.TileService;
import androidx.wear.tiles.RequestBuilders;
import androidx.wear.tiles.TileBuilders;
import androidx.wear.protolayout.LayoutElementBuilders;
import androidx.wear.protolayout.DimensionBuilders;
import androidx.wear.protolayout.ColorBuilders;
import androidx.wear.protolayout.ResourceBuilders;
import androidx.wear.protolayout.TimelineBuilders;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.JSONObject;

public class RitmoTile extends TileService {
    private LayoutElementBuilders.Text label(String text,int size,int color){
        return new LayoutElementBuilders.Text.Builder().setText(text).setMaxLines(2)
            .setFontStyle(new LayoutElementBuilders.FontStyle.Builder().setSize(DimensionBuilders.sp(size)).setColor(ColorBuilders.argb(color)).build()).build();
    }
    @Override protected ListenableFuture<TileBuilders.Tile> onTileRequest(RequestBuilders.TileRequest req){
        RitmoApi api=new RitmoApi(this);JSONObject data=api.signedIn()?api.cached():null;JSONObject next=Plan.next(data);
        LayoutElementBuilders.Column.Builder col=new LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.wrap())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(label("Ritmo.",18,0xff79d9ff))
            .addContent(label(!api.signedIn()?"Abre o Ritmo":next==null?"Sem atividades":"A seguir",12,0xffadc5da));
        if(next!=null){col.addContent(label(Plan.start(next).toLocalDate().equals(Plan.today())?next.optString("a"):Plan.start(next).toLocalDate()+" "+next.optString("a"),18,0xffffa35c));col.addContent(label(next.optString("n"),15,0xffffffff));}
        if(data!=null){int[] p=Plan.progress(data,Plan.today());col.addContent(label("Estudo "+Plan.hours(p[0])+" / "+Plan.hours(p[1]),11,0xff79d9ff));col.addContent(label("Ginásio "+p[2]+"/4",11,0xffffa35c));}
        LayoutElementBuilders.Box root=new LayoutElementBuilders.Box.Builder().setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.expand()).setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER).addContent(col.build()).build();
        TimelineBuilders.Timeline tl=new TimelineBuilders.Timeline.Builder().addTimelineEntry(new TimelineBuilders.TimelineEntry.Builder().setLayout(new LayoutElementBuilders.Layout.Builder().setRoot(root).build()).build()).build();
        return Futures.immediateFuture(new TileBuilders.Tile.Builder().setResourcesVersion("1").setFreshnessIntervalMillis(60000).setTileTimeline(tl).build());
    }
    @Override protected ListenableFuture<ResourceBuilders.Resources> onTileResourcesRequest(RequestBuilders.ResourcesRequest req){
        return Futures.immediateFuture(new ResourceBuilders.Resources.Builder().setVersion("1").build());
    }
}
